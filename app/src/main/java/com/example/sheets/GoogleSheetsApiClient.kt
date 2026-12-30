package com.example.sheets

import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class SheetMetadata(
    val spreadsheetId: String,
    val title: String,
    val sheetName: String,
    val sheetId: Int
)

data class DriveSheetFile(
    val id: String,
    val name: String,
    val modifiedTime: String
)

open class SheetsApiException(message: String, val httpCode: Int = 0) : IOException(message)
class SheetsUnauthorizedException(message: String = "Google authorization expired. Please reconnect.") :
    SheetsApiException(message, 401)
class SheetsPermissionException(message: String = "Access denied for this spreadsheet.") :
    SheetsApiException(message, 403)
class SheetsNotFoundException(message: String = "Spreadsheet not found.") :
    SheetsApiException(message, 404)

class GoogleSheetsApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun createFormattedSpreadsheet(
        accessToken: String,
        title: String = "Trials build tracker - Production Line Status"
    ): SheetMetadata = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("properties", JSONObject().apply {
                put("title", title)
            })
            put("sheets", JSONArray().apply {
                put(JSONObject().apply {
                    put("properties", JSONObject().apply {
                        put("title", DEFAULT_SHEET_NAME)
                        put("gridProperties", JSONObject().apply {
                            put("rowCount", 200)
                            put("columnCount", 18)
                            put("frozenRowCount", 1)
                            put("frozenColumnCount", 1)
                        })
                    })
                })
            })
        }

        val responseJson = executeJson(
            Request.Builder()
                .url("https://sheets.googleapis.com/v4/spreadsheets")
                .header("Authorization", "Bearer $accessToken")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )

        val spreadsheetId = responseJson.getString("spreadsheetId")
        val props = responseJson.getJSONObject("properties")
        val firstSheet = responseJson.getJSONArray("sheets")
            .getJSONObject(0)
            .getJSONObject("properties")

        SheetMetadata(
            spreadsheetId = spreadsheetId,
            title = props.optString("title", title),
            sheetName = firstSheet.optString("title", DEFAULT_SHEET_NAME),
            sheetId = firstSheet.optInt("sheetId", 0)
        )
    }

    suspend fun getSpreadsheetMetadata(
        accessToken: String,
        spreadsheetId: String
    ): SheetMetadata = withContext(Dispatchers.IO) {
        val safeId = encodeSegment(spreadsheetId)
        val url = "https://sheets.googleapis.com/v4/spreadsheets/$safeId" +
            "?fields=spreadsheetId,properties.title,sheets(properties(sheetId,title))"
        val json = executeJson(
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
        )
        val sheets = json.optJSONArray("sheets") ?: JSONArray()
        var chosenTitle = DEFAULT_SHEET_NAME
        var chosenId = 0
        if (sheets.length() > 0) {
            var matchedPreferred = false
            for (i in 0 until sheets.length()) {
                val sp = sheets.getJSONObject(i).getJSONObject("properties")
                if (sp.optString("title").equals(DEFAULT_SHEET_NAME, ignoreCase = true)) {
                    chosenTitle = sp.getString("title")
                    chosenId = sp.optInt("sheetId", 0)
                    matchedPreferred = true
                    break
                }
            }
            if (!matchedPreferred) {
                val first = sheets.getJSONObject(0).getJSONObject("properties")
                chosenTitle = first.optString("title", "Sheet1")
                chosenId = first.optInt("sheetId", 0)
            }
        }

        SheetMetadata(
            spreadsheetId = json.getString("spreadsheetId"),
            title = json.optJSONObject("properties")?.optString("title").orEmpty()
                .ifBlank { "Production Sheet" },
            sheetName = chosenTitle,
            sheetId = chosenId
        )
    }

    suspend fun listAccessibleSpreadsheets(
        accessToken: String
    ): List<DriveSheetFile> = withContext(Dispatchers.IO) {
        val query = URLEncoder.encode(
            "mimeType='application/vnd.google-apps.spreadsheet' and trashed=false",
            "UTF-8"
        )
        val url = "https://www.googleapis.com/drive/v3/files" +
            "?q=$query&orderBy=modifiedTime%20desc&pageSize=25&fields=files(id,name,modifiedTime)"
        val json = executeJson(
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
        )
        val arr = json.optJSONArray("files") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val f = arr.getJSONObject(i)
                add(
                    DriveSheetFile(
                        id = f.getString("id"),
                        name = f.optString("name", "Untitled Sheet"),
                        modifiedTime = f.optString("modifiedTime", "")
                    )
                )
            }
        }
    }

    suspend fun pushRecords(
        accessToken: String,
        meta: SheetMetadata,
        records: List<ProductionRecord>
    ) = withContext(Dispatchers.IO) {
        val safeId = encodeSegment(meta.spreadsheetId)
        val totalRows = 1 + records.size * ROWS_PER_RECORD
        val clearRowsEnd = maxOf(totalRows + 40, 200)

        // 1. Ensure enough grid size and clear previous merges so reshaping never fails
        val preBatch = JSONArray().apply {
            put(JSONObject().apply {
                put("updateSheetProperties", JSONObject().apply {
                    put("properties", JSONObject().apply {
                        put("sheetId", meta.sheetId)
                        put("gridProperties", JSONObject().apply {
                            put("rowCount", maxOf(totalRows + 30, 100))
                            put("columnCount", 18)
                            put("frozenRowCount", 1)
                            put("frozenColumnCount", 1)
                        })
                    })
                    put("fields", "gridProperties(rowCount,columnCount,frozenRowCount,frozenColumnCount)")
                })
            })
            put(JSONObject().apply {
                put("unmergeCells", JSONObject().apply {
                    put("range", gridRange(meta.sheetId, 0, maxOf(totalRows + 30, 100), 0, 18))
                })
            })
        }
        executeBatchUpdate(accessToken, safeId, preBatch)

        val sheetRef = escapeSheetTitle(meta.sheetName)
        // 2. Clear old cell values in range A1:R{clearRowsEnd}
        val clearRange = encodeSegment("$sheetRef!A1:R$clearRowsEnd")
        executeJson(
            Request.Builder()
                .url("https://sheets.googleapis.com/v4/spreadsheets/$safeId/values/$clearRange:clear")
                .header("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        )

        // 3. Build values matching the exact reference spreadsheet layout (5 sub-rows per work order)
        val valuesMatrix = JSONArray()
        valuesMatrix.put(JSONArray().apply {
            HEADER_TITLES.forEach { put(it) }
        })

        records.forEach { r ->
            val cfgRows = listOf(
                "Recording" to r.cfgRecording,
                "Non Recording" to r.cfgNonRecording,
                "Laser" to r.cfgLaser,
                "LRF" to r.cfgLrf,
                "12 Pin LEMO" to r.cfg12PinLemo,
                "16 Pin LEMO" to r.cfg16PinLemo
            )
            cfgRows.forEachIndexed { idx, (label, checked) ->
                val rowArr = JSONArray()
                if (idx == 0) {
                    rowArr.put(r.slNo)
                    rowArr.put(r.date)
                    rowArr.put(r.workOrder)
                    rowArr.put(r.modelName)
                    rowArr.put(r.qty)
                    rowArr.put(r.boardNumbers)
                    rowArr.put(r.tuveNumbers)
                    rowArr.put(r.unitSlNo)
                } else {
                    repeat(8) { rowArr.put("") }
                }
                rowArr.put(label)
                rowArr.put(checked)
                if (idx == 0) {
                    rowArr.put(r.oledSpec)
                    rowArr.put(r.sensorSpec)
                    rowArr.put(r.otherSpec)
                    rowArr.put(r.buildIssues)
                    rowArr.put(r.status)
                    rowArr.put(r.builtBy)
                    rowArr.put(r.location)
                    rowArr.put(r.remarks)
                } else {
                    repeat(8) { rowArr.put("") }
                }
                valuesMatrix.put(rowArr)
            }
        }

        val writeRangeA1 = "$sheetRef!A1:R$totalRows"
        val writeRange = encodeSegment(writeRangeA1)
        val valuesPayload = JSONObject().apply {
            put("range", writeRangeA1)
            put("majorDimension", "ROWS")
            put("values", valuesMatrix)
        }
        executeJson(
            Request.Builder()
                .url("https://sheets.googleapis.com/v4/spreadsheets/$safeId/values/$writeRange?valueInputOption=USER_ENTERED")
                .header("Authorization", "Bearer $accessToken")
                .put(valuesPayload.toString().toRequestBody(jsonMediaType))
                .build()
        )

        // 4. Apply Google Sheet reference styling (peach header, merges, borders, checkboxes, dropdowns, pill tints)
        val styleRequests = buildReferenceFormatRequests(meta.sheetId, records)
        executeBatchUpdate(accessToken, safeId, styleRequests)
    }

    suspend fun pullRecords(
        accessToken: String,
        meta: SheetMetadata
    ): List<ProductionRecord> = withContext(Dispatchers.IO) {
        val safeId = encodeSegment(meta.spreadsheetId)
        val sheetRef = escapeSheetTitle(meta.sheetName)
        val range = encodeSegment("$sheetRef!A2:R600")
        val url = "https://sheets.googleapis.com/v4/spreadsheets/$safeId/values/$range" +
            "?valueRenderOption=UNFORMATTED_VALUE"
        val json = executeJson(
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
        )
        val rows = json.optJSONArray("values") ?: return@withContext emptyList()
        if (rows.length() == 0) return@withContext emptyList()

        // Detect whether rows use our 6-row grouped config matrix (col I has "Recording"/"Non Recording"/"Laser"/etc.)
        val isGrouped = (0 until minOf(rows.length(), 10)).any { i ->
            val colI = rows.optJSONArray(i)?.cellStr(8).orEmpty().lowercase(Locale.US)
            colI == "recording" || colI == "non recording" || colI == "laser" || colI == "lrf" || colI.contains("lemo")
        }

        if (isGrouped) {
            parseGroupedRows(rows)
        } else {
            parseFlatRows(rows)
        }
    }

    private fun parseGroupedRows(rows: JSONArray): List<ProductionRecord> {
        val out = mutableListOf<ProductionRecord>()
        var i = 0
        while (i < rows.length()) {
            val head = rows.optJSONArray(i)
            val slRaw = head?.cellStr(0).orEmpty()
            val workOrder = head?.cellStr(2).orEmpty()
            val modelName = head?.cellStr(3).orEmpty()
            val unitSlNo = head?.cellStr(7).orEmpty()
            val hasBlockData = slRaw.isNotBlank() || workOrder.isNotBlank() ||
                modelName.isNotBlank() || unitSlNo.isNotBlank()

            if (!hasBlockData) {
                i++
                continue
            }

            var cfgRec = false
            var cfgNonRec = false
            var cfgLaser = false
            var cfgLrf = false
            var cfg12 = false
            var cfg16 = false

            // Read up to 6 rows for Unit Configuration checkboxes
            for (offset in 0 until ROWS_PER_RECORD) {
                val subRow = rows.optJSONArray(i + offset) ?: continue
                val cfgLabel = subRow.cellStr(8).trim().lowercase(Locale.US)
                val checked = subRow.cellBool(9)
                when {
                    cfgLabel.contains("non") && cfgLabel.contains("record") -> cfgNonRec = checked
                    cfgLabel.contains("record") -> cfgRec = checked
                    cfgLabel.contains("laser") -> cfgLaser = checked
                    cfgLabel == "lrf" -> cfgLrf = checked
                    cfgLabel.contains("12") -> cfg12 = checked
                    cfgLabel.contains("16") -> cfg16 = checked
                }
            }

            val slNo = slRaw.toDoubleOrNull()?.toInt() ?: (out.size + 1)
            val qty = head?.cellStr(4)?.toDoubleOrNull()?.toInt() ?: 1
            out.add(
                ProductionRecord(
                    slNo = slNo,
                    date = head?.cellStr(1).orEmpty(),
                    workOrder = workOrder,
                    modelName = modelName,
                    qty = qty.coerceAtLeast(0),
                    boardNumbers = head?.cellStr(5).orEmpty(),
                    tuveNumbers = head?.cellStr(6).orEmpty(),
                    unitSlNo = unitSlNo,
                    cfgRecording = cfgRec,
                    cfgNonRecording = cfgNonRec,
                    cfgLaser = cfgLaser,
                    cfgLrf = cfgLrf,
                    cfg12PinLemo = cfg12,
                    cfg16PinLemo = cfg16,
                    oledSpec = head?.cellStr(10).orEmpty(),
                    sensorSpec = head?.cellStr(11).orEmpty(),
                    otherSpec = head?.cellStr(12).orEmpty(),
                    buildIssues = head?.cellStr(13).orEmpty(),
                    status = head?.cellStr(14).orEmpty()
                        .uppercase(Locale.US)
                        .ifBlank { ProductionOptions.STATUS_WIP },
                    builtBy = head?.cellStr(15).orEmpty(),
                    location = head?.cellStr(16).orEmpty()
                        .ifBlank { ProductionOptions.LOC_ASSEMBLY },
                    remarks = head?.cellStr(17).orEmpty()
                )
            )
            i += ROWS_PER_RECORD
        }
        return out
    }

    private fun parseFlatRows(rows: JSONArray): List<ProductionRecord> {
        val out = mutableListOf<ProductionRecord>()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONArray(i) ?: continue
            val workOrder = row.cellStr(2)
            val modelName = row.cellStr(3)
            val unitSlNo = row.cellStr(7)
            if (workOrder.isBlank() && modelName.isBlank() && unitSlNo.isBlank()) continue
            val slNo = row.cellStr(0).toDoubleOrNull()?.toInt() ?: (out.size + 1)
            val qty = row.cellStr(4).toDoubleOrNull()?.toInt() ?: 1
            out.add(
                ProductionRecord(
                    slNo = slNo,
                    date = row.cellStr(1),
                    workOrder = workOrder,
                    modelName = modelName,
                    qty = qty.coerceAtLeast(0),
                    boardNumbers = row.cellStr(5),
                    tuveNumbers = row.cellStr(6),
                    unitSlNo = unitSlNo,
                    oledSpec = row.cellStr(10),
                    sensorSpec = row.cellStr(11),
                    otherSpec = row.cellStr(12),
                    buildIssues = row.cellStr(13),
                    status = row.cellStr(14).uppercase(Locale.US)
                        .ifBlank { ProductionOptions.STATUS_WIP },
                    builtBy = row.cellStr(15),
                    location = row.cellStr(16).ifBlank { ProductionOptions.LOC_ASSEMBLY },
                    remarks = row.cellStr(17)
                )
            )
        }
        return out
    }

    private fun buildReferenceFormatRequests(
        sheetId: Int,
        records: List<ProductionRecord>
    ): JSONArray {
        val reqs = JSONArray()
        val totalRows = 1 + records.size * ROWS_PER_RECORD

        // Merge "Unit Configuration" header across I1:J1
        reqs.put(mergeReq(sheetId, 0, 1, 8, 10))

        // Style peach header row (#FCE5CD) matching reference screenshot
        reqs.put(
            repeatCellFormat(
                range = gridRange(sheetId, 0, 1, 0, 18),
                bgHex = "#FCE5CD",
                fgHex = "#1F2328",
                bold = true,
                hAlign = "CENTER",
                wrap = "WRAP",
                fontSize = 10
            )
        )

        // Base body alignment & wrap
        if (totalRows > 1) {
            reqs.put(
                repeatCellFormat(
                    range = gridRange(sheetId, 1, totalRows, 0, 18),
                    bgHex = "#FFFFFF",
                    fgHex = "#1F2328",
                    bold = false,
                    hAlign = "CENTER",
                    wrap = "WRAP",
                    fontSize = 9
                )
            )
            // Left align Unit Config labels (col I) and text columns (M, N, R)
            reqs.put(repeatAlign(gridRange(sheetId, 1, totalRows, 8, 9), "LEFT"))
            reqs.put(repeatAlign(gridRange(sheetId, 1, totalRows, 12, 14), "LEFT"))
            reqs.put(repeatAlign(gridRange(sheetId, 1, totalRows, 17, 18), "LEFT"))

            // Real checkboxes in column J
            reqs.put(JSONObject().apply {
                put("setDataValidation", JSONObject().apply {
                    put("range", gridRange(sheetId, 1, totalRows, 9, 10))
                    put("rule", JSONObject().apply {
                        put("condition", JSONObject().apply { put("type", "BOOLEAN") })
                        put("strict", true)
                    })
                })
            })

            // Header row height
            reqs.put(rowHeightReq(sheetId, 0, 1, 44))
            // Data sub-row height
            reqs.put(rowHeightReq(sheetId, 1, totalRows, 28))
        }

        // Borders on header + data grid
        reqs.put(JSONObject().apply {
            put("updateBorders", JSONObject().apply {
                put("range", gridRange(sheetId, 0, totalRows, 0, 18))
                val thin = JSONObject().apply {
                    put("style", "SOLID")
                    put("color", hexColor("#9AA0A6"))
                }
                put("top", thin)
                put("bottom", thin)
                put("left", thin)
                put("right", thin)
                put("innerHorizontal", thin)
                put("innerVertical", thin)
            })
        })

        // Column widths matching reference spreadsheet proportions
        val colWidths = intArrayOf(
            52, 92, 86, 116, 48, 104, 118, 116,
            112, 36, 116, 116, 130, 146, 136, 104, 112, 160
        )
        colWidths.forEachIndexed { colIdx, px ->
            reqs.put(JSONObject().apply {
                put("updateDimensionProperties", JSONObject().apply {
                    put("range", JSONObject().apply {
                        put("sheetId", sheetId)
                        put("dimension", "COLUMNS")
                        put("startIndex", colIdx)
                        put("endIndex", colIdx + 1)
                    })
                    put("properties", JSONObject().apply { put("pixelSize", px) })
                    put("fields", "pixelSize")
                })
            })
        }

        // Per-record merges, color pills, and dropdown validations
        records.forEachIndexed { idx, r ->
            val startRow = 1 + idx * ROWS_PER_RECORD
            val endRow = startRow + ROWS_PER_RECORD

            // Merge A..H (0..8) and K..R (10..18)
            for (c in 0 until 8) {
                reqs.put(mergeReq(sheetId, startRow, endRow, c, c + 1))
            }
            for (c in 10 until 18) {
                reqs.put(mergeReq(sheetId, startRow, endRow, c, c + 1))
            }

            // Bold SL NO, Work Order, Qty
            reqs.put(repeatBold(gridRange(sheetId, startRow, startRow + 1, 0, 1), true))
            reqs.put(repeatBold(gridRange(sheetId, startRow, startRow + 1, 2, 3), true))
            reqs.put(repeatBold(gridRange(sheetId, startRow, startRow + 1, 4, 5), true))

            // Color pills matching reference Google Sheet
            reqs.put(cellBgFg(sheetId, startRow, endRow, 3, "#D9EAD3", "#137333", bold = true)) // Model
            val (oledBg, oledFg) = oledHex(r.oledSpec)
            reqs.put(cellBgFg(sheetId, startRow, endRow, 10, oledBg, oledFg, bold = true))
            val (sensorBg, sensorFg) = sensorHex(r.sensorSpec)
            reqs.put(cellBgFg(sheetId, startRow, endRow, 11, sensorBg, sensorFg, bold = true))
            if (r.buildIssues.isNotBlank()) {
                reqs.put(cellBgFg(sheetId, startRow, endRow, 13, "#FCE8E6", "#A50E0E", bold = false))
            }
            val (stBg, stFg) = statusHex(r.status)
            reqs.put(cellBgFg(sheetId, startRow, endRow, 14, stBg, stFg, bold = true))
            if (r.builtBy.isNotBlank()) {
                reqs.put(cellBgFg(sheetId, startRow, endRow, 15, "#990000", "#FFFFFF", bold = true))
            }
            val (locBg, locFg) = locationHex(r.location)
            reqs.put(cellBgFg(sheetId, startRow, endRow, 16, locBg, locFg, bold = true))

            // Real Google Sheets dropdown lists on merged cells
            reqs.put(dropdownValidation(sheetId, startRow, endRow, 10, ProductionOptions.oledSpecs))
            reqs.put(dropdownValidation(sheetId, startRow, endRow, 11, ProductionOptions.sensorSpecs))
            reqs.put(dropdownValidation(sheetId, startRow, endRow, 14, ProductionOptions.statuses))
            reqs.put(dropdownValidation(sheetId, startRow, endRow, 16, ProductionOptions.locations))
        }

        return reqs
    }

    private fun executeBatchUpdate(accessToken: String, safeId: String, requests: JSONArray) {
        if (requests.length() == 0) return
        val body = JSONObject().apply { put("requests", requests) }
        executeJson(
            Request.Builder()
                .url("https://sheets.googleapis.com/v4/spreadsheets/$safeId:batchUpdate")
                .header("Authorization", "Bearer $accessToken")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
        )
    }

    private fun executeJson(request: Request): JSONObject {
        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            when (response.code) {
                401 -> throw SheetsUnauthorizedException()
                403 -> throw SheetsPermissionException(extractErrorMessage(rawBody, "Access denied."))
                404 -> throw SheetsNotFoundException(extractErrorMessage(rawBody, "Spreadsheet not found."))
            }
            if (!response.isSuccessful) {
                throw SheetsApiException(
                    extractErrorMessage(rawBody, "Google Sheets request failed (${response.code})."),
                    response.code
                )
            }
            return if (rawBody.isBlank()) JSONObject() else JSONObject(rawBody)
        }
    }

    private fun extractErrorMessage(rawBody: String, fallback: String): String =
        runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: fallback

    private fun escapeSheetTitle(name: String): String =
        "'${name.replace("'", "''")}'"

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun JSONArray.cellStr(index: Int): String {
        if (index >= length()) return ""
        val value = opt(index) ?: return ""
        if (value == JSONObject.NULL) return ""
        return value.toString().trim()
    }

    private fun JSONArray.cellBool(index: Int): Boolean {
        if (index >= length()) return false
        return when (val v = opt(index)) {
            is Boolean -> v
            is String -> {
                val s = v.trim().lowercase(Locale.US)
                s == "true" || s == "yes" || s == "1" || s == "☑" || s == "checked"
            }
            is Number -> v.toInt() != 0
            else -> false
        }
    }

    private fun gridRange(sheetId: Int, startRow: Int, endRow: Int, startCol: Int, endCol: Int) =
        JSONObject().apply {
            put("sheetId", sheetId)
            put("startRowIndex", startRow)
            put("endRowIndex", endRow)
            put("startColumnIndex", startCol)
            put("endColumnIndex", endCol)
        }

    private fun mergeReq(sheetId: Int, startRow: Int, endRow: Int, startCol: Int, endCol: Int) =
        JSONObject().apply {
            put("mergeCells", JSONObject().apply {
                put("range", gridRange(sheetId, startRow, endRow, startCol, endCol))
                put("mergeType", "MERGE_ALL")
            })
        }

    private fun rowHeightReq(sheetId: Int, startRow: Int, endRow: Int, px: Int) =
        JSONObject().apply {
            put("updateDimensionProperties", JSONObject().apply {
                put("range", JSONObject().apply {
                    put("sheetId", sheetId)
                    put("dimension", "ROWS")
                    put("startIndex", startRow)
                    put("endIndex", endRow)
                })
                put("properties", JSONObject().apply { put("pixelSize", px) })
                put("fields", "pixelSize")
            })
        }

    private fun cellBgFg(
        sheetId: Int,
        startRow: Int,
        endRow: Int,
        col: Int,
        bgHex: String,
        fgHex: String,
        bold: Boolean
    ) = repeatCellFormat(
        range = gridRange(sheetId, startRow, endRow, col, col + 1),
        bgHex = bgHex,
        fgHex = fgHex,
        bold = bold,
        hAlign = "CENTER",
        wrap = "WRAP",
        fontSize = 9
    )

    private fun repeatCellFormat(
        range: JSONObject,
        bgHex: String,
        fgHex: String,
        bold: Boolean,
        hAlign: String,
        wrap: String,
        fontSize: Int
    ) = JSONObject().apply {
        put("repeatCell", JSONObject().apply {
            put("range", range)
            put("cell", JSONObject().apply {
                put("userEnteredFormat", JSONObject().apply {
                    put("backgroundColor", hexColor(bgHex))
                    put("horizontalAlignment", hAlign)
                    put("verticalAlignment", "MIDDLE")
                    put("wrapStrategy", wrap)
                    put("textFormat", JSONObject().apply {
                        put("bold", bold)
                        put("fontSize", fontSize)
                        put("foregroundColor", hexColor(fgHex))
                    })
                })
            })
            put("fields", "userEnteredFormat(backgroundColor,horizontalAlignment,verticalAlignment,wrapStrategy,textFormat(bold,fontSize,foregroundColor))")
        })
    }

    private fun repeatAlign(range: JSONObject, hAlign: String) = JSONObject().apply {
        put("repeatCell", JSONObject().apply {
            put("range", range)
            put("cell", JSONObject().apply {
                put("userEnteredFormat", JSONObject().apply {
                    put("horizontalAlignment", hAlign)
                })
            })
            put("fields", "userEnteredFormat.horizontalAlignment")
        })
    }

    private fun repeatBold(range: JSONObject, bold: Boolean) = JSONObject().apply {
        put("repeatCell", JSONObject().apply {
            put("range", range)
            put("cell", JSONObject().apply {
                put("userEnteredFormat", JSONObject().apply {
                    put("textFormat", JSONObject().apply { put("bold", bold) })
                })
            })
            put("fields", "userEnteredFormat.textFormat.bold")
        })
    }

    private fun dropdownValidation(
        sheetId: Int,
        startRow: Int,
        endRow: Int,
        col: Int,
        values: List<String>
    ) = JSONObject().apply {
        put("setDataValidation", JSONObject().apply {
            put("range", gridRange(sheetId, startRow, endRow, col, col + 1))
            put("rule", JSONObject().apply {
                put("condition", JSONObject().apply {
                    put("type", "ONE_OF_LIST")
                    put("values", JSONArray().apply {
                        values.forEach { v -> put(JSONObject().apply { put("userEnteredValue", v) }) }
                    })
                })
                put("showCustomUi", true)
                put("strict", false)
            })
        })
    }

    private fun hexColor(hex: String): JSONObject {
        val clean = hex.removePrefix("#")
        val r = clean.substring(0, 2).toInt(16) / 255.0
        val g = clean.substring(2, 4).toInt(16) / 255.0
        val b = clean.substring(4, 6).toInt(16) / 255.0
        return JSONObject().apply {
            put("red", r)
            put("green", g)
            put("blue", b)
        }
    }

    private fun statusHex(status: String): Pair<String, String> = when (status.trim().uppercase(Locale.US)) {
        "COMPLETED" -> "#D9EAD3" to "#137333"
        "WORK IN PROGRESS", "WIP" -> "#FCE8B2" to "#8C4F00"
        else -> "#E8EAED" to "#3C4043"
    }

    private fun oledHex(spec: String): Pair<String, String> = when (spec.trim().uppercase(Locale.US)) {
        "KOPIN OLED" -> "#F4CCCC" to "#A61C1C"
        "XGA OLED" -> "#EAD1DC" to "#741B47"
        else -> "#FFFFFF" to "#1F2328"
    }

    private fun sensorHex(spec: String): Pair<String, String> = when (spec.trim().uppercase(Locale.US)) {
        "ATTO" -> "#F9CB9C" to "#783F04"
        "ATHENA" -> "#D2E3FC" to "#185ABC"
        "COOLED SENSOR" -> "#CEEAD6" to "#0D652D"
        "II TUBE" -> "#FCE8B2" to "#7F4E00"
        else -> "#FFFFFF" to "#1F2328"
    }

    private fun locationHex(loc: String): Pair<String, String> = when (loc.trim().uppercase(Locale.US)) {
        "ASSEMBLY" -> "#D9EAD3" to "#137333"
        "UE TEST" -> "#DCE4FA" to "#283593"
        else -> "#FFFFFF" to "#1F2328"
    }

    companion object {
        const val DEFAULT_SHEET_NAME = "Production Line"
        const val ROWS_PER_RECORD = 6

        private val HEADER_TITLES = listOf(
            "SL NO", "Date", "Work Order", "Model Name", "Qty",
            "BOARD NO", "TUVE SL NO", "Unit SL no",
            "Unit Configuration", "", "OLED Specification", "Sensor Specification",
            "Other specification", "Build Issues", "Status", "Unit Build by",
            "Unit Location", "Remarks"
        )

        fun computeRecordsHash(records: List<ProductionRecord>): String {
            val md = MessageDigest.getInstance("SHA-256")
            records.sortedWith(compareBy({ it.slNo }, { it.workOrder }, { it.unitSlNo }))
                .forEach { r ->
                    val line = listOf(
                        r.slNo, r.date, r.workOrder, r.modelName, r.qty,
                        r.boardNumbers, r.tuveNumbers, r.unitSlNo,
                        r.cfgRecording, r.cfgNonRecording, r.cfgLaser, r.cfgLrf, r.cfg12PinLemo, r.cfg16PinLemo,
                        r.oledSpec, r.sensorSpec, r.otherSpec, r.buildIssues,
                        r.status, r.builtBy, r.location, r.remarks
                    ).joinToString("\u001F")
                    md.update(line.toByteArray(Charsets.UTF_8))
                    md.update('\u001E'.code.toByte())
                }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
