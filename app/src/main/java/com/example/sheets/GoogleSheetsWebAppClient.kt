package com.example.sheets

import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class GoogleSheetsWebAppClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun pushRecords(
        webAppUrl: String,
        tabName: String,
        spreadsheetId: String,
        records: List<ProductionRecord>
    ): Int = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!isValidWebAppUrl(cleanUrl)) {
            throw SheetsApiException("Enter a valid Google Apps Script Web App URL (https://script.google.com/macros/s/.../exec).")
        }

        val payload = JSONObject().apply {
            put("action", "save")
            put("tabName", tabName.ifBlank { GoogleSheetsApiClient.DEFAULT_SHEET_NAME })
            if (spreadsheetId.isNotBlank()) {
                put("spreadsheetId", spreadsheetId)
            }
            put("headers", JSONArray(EXPORT_HEADERS))
            put("records", JSONArray().apply {
                records.forEach { put(recordToJson(it)) }
            })
        }

        val request = Request.Builder()
            .url(cleanUrl)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty().trim()
            if (!response.isSuccessful) {
                throw SheetsApiException("Web App save failed (${response.code}). Check deployment access ('Anyone').")
            }
            if (raw.startsWith("{")) {
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (obj != null) {
                    if (obj.has("ok") && !obj.optBoolean("ok", true)) {
                        throw SheetsApiException(obj.optString("error", "Web App returned an error."))
                    }
                    return@withContext obj.optInt("count", records.size)
                }
            }
            records.size
        }
    }

    suspend fun pullRecords(
        webAppUrl: String,
        tabName: String,
        spreadsheetId: String
    ): List<ProductionRecord> = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!isValidWebAppUrl(cleanUrl)) {
            throw SheetsApiException("Enter a valid Google Apps Script Web App URL (https://script.google.com/macros/s/.../exec).")
        }

        val base = cleanUrl.toHttpUrlOrNull()
            ?: throw SheetsApiException("Invalid Web App URL.")

        val url = base.newBuilder()
            .addQueryParameter("action", "import")
            .addQueryParameter("tabName", tabName.ifBlank { GoogleSheetsApiClient.DEFAULT_SHEET_NAME })
            .apply {
                if (spreadsheetId.isNotBlank()) {
                    addQueryParameter("spreadsheetId", spreadsheetId)
                }
            }
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty().trim()
            if (!response.isSuccessful) {
                throw SheetsApiException("Web App import failed (${response.code}). Check deployment access ('Anyone').")
            }
            if (raw.isBlank()) return@withContext emptyList()
            if (raw.startsWith("<")) {
                throw SheetsApiException("Web App returned HTML instead of JSON. Redeploy with access set to 'Anyone'.")
            }

            try {
                if (raw.startsWith("[")) {
                    return@withContext parseRecordArray(JSONArray(raw))
                }
                val obj = JSONObject(raw)
                if (obj.has("ok") && !obj.optBoolean("ok", true)) {
                    throw SheetsApiException(obj.optString("error", "Web App returned an error."))
                }
                val recordsArr = obj.optJSONArray("records")
                if (recordsArr != null) {
                    return@withContext parseRecordArray(recordsArr)
                }
                val dataArr = obj.optJSONArray("data")
                if (dataArr != null) {
                    return@withContext parseRecordArray(dataArr)
                }
                emptyList()
            } catch (e: SheetsApiException) {
                throw e
            } catch (e: Exception) {
                throw IOException("Unable to parse Web App response: ${e.message}")
            }
        }
    }

    private fun recordToJson(r: ProductionRecord): JSONObject = JSONObject().apply {
        put("slNo", r.slNo)
        put("date", r.date)
        put("workOrder", r.workOrder)
        put("modelName", r.modelName)
        put("qty", r.qty)
        put("boardNumbers", r.boardNumbers)
        put("tuveNumbers", r.tuveNumbers)
        put("unitSlNo", r.unitSlNo)
        put("cfgRecording", r.cfgRecording)
        put("cfgNonRecording", r.cfgNonRecording)
        put("cfgLaser", r.cfgLaser)
        put("cfgLrf", r.cfgLrf)
        put("cfg12PinLemo", r.cfg12PinLemo)
        put("cfg16PinLemo", r.cfg16PinLemo)
        put("oledSpec", r.oledSpec)
        put("sensorSpec", r.sensorSpec)
        put("otherSpec", r.otherSpec)
        put("buildIssues", r.buildIssues)
        put("status", r.status)
        put("builtBy", r.builtBy)
        put("location", r.location)
        put("remarks", r.remarks)
    }

    private fun parseRecordArray(arr: JSONArray): List<ProductionRecord> {
        val result = mutableListOf<ProductionRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawStatus = obj.optString("status", ProductionOptions.STATUS_WIP).trim()
            val normalizedStatus = if (rawStatus.equals("WAITING", ignoreCase = true) || rawStatus.isBlank()) {
                ProductionOptions.STATUS_WIP
            } else {
                rawStatus
            }
            val modelName = obj.optString("modelName", "").trim()
            val workOrder = obj.optString("workOrder", "").trim()
            val unitSl = obj.optString("unitSlNo", "").trim()
            if (modelName.isBlank() && workOrder.isBlank() && unitSl.isBlank() && !obj.has("slNo")) {
                continue
            }
            result.add(
                ProductionRecord(
                    slNo = obj.optInt("slNo", i + 1).coerceAtLeast(1),
                    date = obj.optString("date", ""),
                    workOrder = workOrder,
                    modelName = modelName,
                    qty = obj.optInt("qty", 1).coerceAtLeast(1),
                    boardNumbers = obj.optString("boardNumbers", ""),
                    tuveNumbers = obj.optString("tuveNumbers", ""),
                    unitSlNo = unitSl,
                    cfgRecording = obj.optBoolean("cfgRecording", false),
                    cfgNonRecording = obj.optBoolean("cfgNonRecording", false),
                    cfgLaser = obj.optBoolean("cfgLaser", false),
                    cfgLrf = obj.optBoolean("cfgLrf", false),
                    cfg12PinLemo = obj.optBoolean("cfg12PinLemo", false),
                    cfg16PinLemo = obj.optBoolean("cfg16PinLemo", false),
                    oledSpec = obj.optString("oledSpec", ""),
                    sensorSpec = obj.optString("sensorSpec", ""),
                    otherSpec = obj.optString("otherSpec", ""),
                    buildIssues = obj.optString("buildIssues", ""),
                    status = normalizedStatus,
                    builtBy = obj.optString("builtBy", ""),
                    location = obj.optString("location", ProductionOptions.LOC_ASSEMBLY).ifBlank {
                        ProductionOptions.LOC_ASSEMBLY
                    },
                    remarks = obj.optString("remarks", "")
                )
            )
        }
        return result
    }

    companion object {
        private val EXPORT_HEADERS = listOf(
            "slNo", "date", "workOrder", "modelName", "qty",
            "boardNumbers", "tuveNumbers", "unitSlNo",
            "cfgRecording", "cfgNonRecording", "cfgLaser", "cfgLrf", "cfg12PinLemo", "cfg16PinLemo",
            "oledSpec", "sensorSpec", "otherSpec", "buildIssues",
            "status", "builtBy", "location", "remarks"
        )

        fun isValidWebAppUrl(raw: String): Boolean {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("https://")) return false
            val parsed = trimmed.toHttpUrlOrNull() ?: return false
            val hostOk = parsed.host.equals("script.google.com", ignoreCase = true) ||
                parsed.host.equals("script.googleusercontent.com", ignoreCase = true)
            return hostOk && parsed.encodedPath.contains("/macros/s/")
        }

        const val APPS_SCRIPT_TEMPLATE = """function getTargetSheet_(tabName, spreadsheetId) {
  var ss = spreadsheetId ? SpreadsheetApp.openById(spreadsheetId) : SpreadsheetApp.getActiveSpreadsheet();
  var name = tabName || 'UnitRecords';
  var sheet = ss.getSheetByName(name);
  if (!sheet) sheet = ss.insertSheet(name);
  return sheet;
}

function doPost(e) {
  var body = JSON.parse(e.postData.contents || '{}');
  var sheet = getTargetSheet_(body.tabName, body.spreadsheetId);
  var headers = body.headers || [];
  var records = body.records || [];
  sheet.clearContents();
  if (headers.length > 0) sheet.appendRow(headers);
  if (records.length > 0 && headers.length > 0) {
    var rows = records.map(function(r) {
      return headers.map(function(h) { return r[h] === undefined || r[h] === null ? '' : r[h]; });
    });
    sheet.getRange(2, 1, rows.length, headers.length).setValues(rows);
  }
  return ContentService.createTextOutput(JSON.stringify({ ok: true, count: records.length }))
    .setMimeType(ContentService.MimeType.JSON);
}

function doGet(e) {
  var sheet = getTargetSheet_(e.parameter.tabName, e.parameter.spreadsheetId);
  var values = sheet.getDataRange().getValues();
  if (values.length <= 1) {
    return ContentService.createTextOutput(JSON.stringify({ ok: true, records: [] }))
      .setMimeType(ContentService.MimeType.JSON);
  }
  var headers = values[0];
  var records = values.slice(1).filter(function(row) {
    return row.some(function(cell) { return String(cell).trim() !== ''; });
  }).map(function(row) {
    var obj = {};
    headers.forEach(function(h, idx) { obj[String(h)] = row[idx]; });
    return obj;
  });
  return ContentService.createTextOutput(JSON.stringify({ ok: true, records: records }))
    .setMimeType(ContentService.MimeType.JSON);
}"""
    }
}
