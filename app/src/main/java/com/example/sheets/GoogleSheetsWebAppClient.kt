package com.example.sheets

import androidx.compose.ui.graphics.Color
import com.example.data.ProductionOptions
import com.example.data.ProductionRecord
import com.example.ui.theme.BorderLight
import com.example.ui.theme.BorderStrongLight
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.PillStyle
import com.example.ui.theme.SheetEmerald
import com.example.ui.theme.SheetPills
import com.example.ui.theme.SurfaceWhite
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class SheetsApiException(message: String) : IOException(message)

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
        records: List<ProductionRecord>,
        design: SheetDesignConfig = SheetDesignConfig()
    ): Int = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!isValidWebAppUrl(cleanUrl)) {
            throw SheetsApiException("Enter a valid Google Apps Script Web App URL (https://script.google.com/macros/s/.../exec).")
        }

        val resolved = design.resolved()
        val columns = buildColumnsForDesign(resolved)

        val payload = JSONObject().apply {
            put("action", "save")
            put("layout", if (resolved.useMergedBlocks) "styled_grid" else "styled_flat")
            put("tabName", tabName.ifBlank { DEFAULT_SHEET_NAME })
            if (spreadsheetId.isNotBlank()) {
                put("spreadsheetId", spreadsheetId)
            }
            put("headers", JSONArray(EXPORT_HEADERS))
            put("displayHeaders", JSONArray(columns.map { it.header }))
            put("fieldKeys", JSONArray(columns.map { it.fieldKey }))
            put("columnWidths", JSONArray(columns.map { it.widthPx }))
            put("configLabels", JSONArray(resolved.configItems.map { it.first }))
            put("configKeys", JSONArray(resolved.configItems.map { it.second }))
            put("design", JSONObject().apply {
                put("preset", resolved.preset.name)
                put("useColoredPills", resolved.useColoredPills)
                put("useMergedBlocks", resolved.useMergedBlocks)
                put("useDropdowns", resolved.useDropdowns)
                put("freezeHeaderAndSlNo", resolved.freezeHeaderAndSlNo)
                put("rowHeightPx", resolved.rowDensity.sheetRowHeightPx)
                put("includeWorkAuth", resolved.includeWorkAuth)
                put("includeTender", resolved.includeTender)
                put("includeNonRecording", resolved.includeNonRecording)
            })
            put("palette", JSONObject().apply {
                put("tabColor", SheetEmerald.toHex())
                put("headerBg", resolved.headerPalette.bgHex)
                put("headerFg", resolved.headerPalette.fgHex)
                put("rowEvenBg", SurfaceWhite.toHex())
                put("rowOddBg", "#FAFBFB")
                put("text", InkPrimary.toHex())
                put("gridLine", BorderLight.toHex())
                put("gridLineStrong", BorderStrongLight.toHex())
            })
            put("options", JSONObject().apply {
                put("oled", JSONArray(ProductionOptions.oledSpecs))
                put("sensor", JSONArray(ProductionOptions.sensorSpecs))
                put("status", JSONArray(ProductionOptions.statuses))
                put("location", JSONArray(ProductionOptions.locations))
            })
            put("records", JSONArray().apply {
                records.forEach { put(recordToJson(it, resolved.useColoredPills)) }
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
            .addQueryParameter("tabName", tabName.ifBlank { DEFAULT_SHEET_NAME })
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

    private data class ColumnSpec(
        val header: String,
        val fieldKey: String,
        val widthPx: Int
    )

    private fun buildColumnsForDesign(design: ResolvedSheetDesign): List<ColumnSpec> = buildList {
        add(ColumnSpec("SL NO", "slNo", 58))
        add(ColumnSpec("Date", "date", 100))
        add(ColumnSpec("Work Order", "workOrder", 96))
        add(ColumnSpec("Model Name", "modelName", 140))
        add(ColumnSpec("Qty", "qty", 56))
        add(ColumnSpec("BOARD NO", "boardNumbers", 130))
        add(ColumnSpec("TUVE SL NO", "tuveNumbers", 136))
        add(ColumnSpec("Unit SL no", "unitSlNo", 130))
        if (design.includeWorkAuth) {
            add(ColumnSpec("Work\nAuthorization No", "workAuthNo", 122))
        }
        if (design.includeTender) {
            add(ColumnSpec("Tender No.", "tenderNo", 106))
        }
        add(ColumnSpec("Unit\nConfiguration", "cfgLabel", 116))
        if (design.useMergedBlocks) {
            add(ColumnSpec("", "cfgCheck", 42))
        }
        add(ColumnSpec("OLED\nSpecification", "oledSpec", 136))
        add(ColumnSpec("Sensor\nSpecification", "sensorSpec", 140))
        add(ColumnSpec("Other\nspecification", "otherSpec", 150))
        add(ColumnSpec("Build Issues", "buildIssues", 168))
        add(ColumnSpec("Status", "status", 158))
        add(ColumnSpec("Unit Build\nby", "builtBy", 126))
        add(ColumnSpec("Unit\nLocation", "location", 130))
        add(ColumnSpec("Remarks", "remarks", 180))
    }

    private fun recordToJson(r: ProductionRecord, includePillStyles: Boolean): JSONObject = JSONObject().apply {
        put("slNo", r.slNo)
        put("date", r.date)
        put("workOrder", r.workOrder)
        put("modelName", r.modelName)
        put("qty", r.qty)
        put("boardNumbers", r.boardNumbers)
        put("boardLines", JSONArray(r.boardList()))
        put("tuveNumbers", r.tuveNumbers)
        put("unitSlNo", r.unitSlNo)
        put("workAuthNo", r.workAuthNo)
        put("tenderNo", r.tenderNo)
        put("cfgRecording", r.cfgRecording)
        put("cfgNonRecording", r.cfgNonRecording)
        put("cfgLaser", r.cfgLaser)
        put("cfgLrf", r.cfgLrf)
        put("cfg12PinLemo", r.cfg12PinLemo)
        put("cfg16PinLemo", r.cfg16PinLemo)
        put("cfgSummary", r.activeConfigLabels().joinToString(", "))
        put("oledSpec", r.oledSpec)
        put("sensorSpec", r.sensorSpec)
        put("otherSpec", r.otherSpec)
        put("buildIssues", r.buildIssues)
        put("status", r.status)
        put("builtBy", r.builtBy)
        put("location", r.location)
        put("remarks", r.remarks)
        put("styles", JSONObject().apply {
            if (includePillStyles) {
                if (r.modelName.isNotBlank()) put("modelName", SheetPills.forModel(r.modelName).toJson())
                if (r.oledSpec.isNotBlank()) put("oledSpec", SheetPills.forOled(r.oledSpec).toJson())
                if (r.sensorSpec.isNotBlank()) put("sensorSpec", SheetPills.forSensor(r.sensorSpec).toJson())
                if (r.buildIssues.isNotBlank()) put("buildIssues", SheetPills.IssueTint.toJson())
                if (r.status.isNotBlank()) put("status", SheetPills.forStatus(r.status).toJson())
                if (r.builtBy.isNotBlank()) put("builtBy", SheetPills.forBuilder(r.builtBy).toJson())
                if (r.location.isNotBlank()) put("location", SheetPills.forLocation(r.location).toJson())
            }
        })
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
                    workAuthNo = obj.optString("workAuthNo", ""),
                    tenderNo = obj.optString("tenderNo", ""),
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

    private fun Color.toHex(): String {
        val r = (red * 255f).roundToInt().coerceIn(0, 255)
        val g = (green * 255f).roundToInt().coerceIn(0, 255)
        val b = (blue * 255f).roundToInt().coerceIn(0, 255)
        return "#%02X%02X%02X".format(Locale.US, r, g, b)
    }

    private fun PillStyle.toJson(): JSONObject = JSONObject().apply {
        put("bg", background.toHex())
        put("fg", content.toHex())
    }

    companion object {
        const val DEFAULT_SHEET_NAME = "UnitRecords"

        private val SPREADSHEET_ID_REGEX = Regex("^[a-zA-Z0-9_-]{20,80}$")
        private val SPREADSHEET_URL_REGEX = Regex(
            """^https://docs\.google\.com/spreadsheets/d/([a-zA-Z0-9_-]{20,80})(?:[/?#].*)?$"""
        )

        private val EXPORT_HEADERS = listOf(
            "slNo", "date", "workOrder", "modelName", "qty",
            "boardNumbers", "tuveNumbers", "unitSlNo", "workAuthNo", "tenderNo",
            "cfgRecording", "cfgNonRecording", "cfgLaser", "cfgLrf", "cfg12PinLemo", "cfg16PinLemo",
            "oledSpec", "sensorSpec", "otherSpec", "buildIssues",
            "status", "builtBy", "location", "remarks"
        )

        fun extractSpreadsheetId(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (SPREADSHEET_ID_REGEX.matches(trimmed)) return trimmed
            val match = SPREADSHEET_URL_REGEX.find(trimmed)
            return match?.groupValues?.getOrNull(1)?.takeIf { SPREADSHEET_ID_REGEX.matches(it) }
        }

        fun buildSafeSpreadsheetUrl(spreadsheetId: String): String? {
            val clean = spreadsheetId.trim()
            return if (SPREADSHEET_ID_REGEX.matches(clean)) {
                "https://docs.google.com/spreadsheets/d/$clean/edit"
            } else {
                null
            }
        }

        fun computeRecordsHash(records: List<ProductionRecord>): String {
            val md = MessageDigest.getInstance("SHA-256")
            records.sortedWith(compareBy({ it.slNo }, { it.workOrder }, { it.unitSlNo }))
                .forEach { r ->
                    val line = listOf(
                        r.slNo, r.date, r.workOrder, r.modelName, r.qty,
                        r.boardNumbers, r.tuveNumbers, r.unitSlNo, r.workAuthNo, r.tenderNo,
                        r.cfgRecording, r.cfgNonRecording, r.cfgLaser, r.cfgLrf, r.cfg12PinLemo, r.cfg16PinLemo,
                        r.oledSpec, r.sensorSpec, r.otherSpec, r.buildIssues,
                        r.status.uppercase(Locale.US), r.builtBy, r.location, r.remarks
                    ).joinToString("\u001F")
                    md.update(line.toByteArray(Charsets.UTF_8))
                    md.update('\u001E'.code.toByte())
                }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        fun isValidWebAppUrl(raw: String): Boolean {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("https://")) return false
            val parsed = trimmed.toHttpUrlOrNull() ?: return false
            val hostOk = parsed.host.equals("script.google.com", ignoreCase = true) ||
                parsed.host.equals("script.googleusercontent.com", ignoreCase = true)
            return hostOk && parsed.encodedPath.contains("/macros/s/")
        }

        const val APPS_SCRIPT_TEMPLATE = """// Google Sheet Name: Trials build tracker
// Sheet Tab Name: UnitRecords
// Apps Script Project Name: Trials build tracker Sync

var EXCLUDED_COLUMNS = {
  'photo link': true,
  'photo file id': true,
  'photo preview': true
};

var DEFAULT_HEADERS = [
  'SL NO', 'Date', 'Work Order', 'Model Name', 'Qty',
  'BOARD NO', 'TUVE SL NO', 'Unit SL no',
  'Work\nAuthorization No', 'Tender No.',
  'Unit\nConfiguration', '',
  'OLED\nSpecification', 'Sensor\nSpecification', 'Other\nspecification',
  'Build Issues', 'Status', 'Unit Build\nby', 'Unit\nLocation', 'Remarks'
];

var DEFAULT_FIELD_KEYS = [
  'slNo', 'date', 'workOrder', 'modelName', 'qty',
  'boardNumbers', 'tuveNumbers', 'unitSlNo', 'workAuthNo', 'tenderNo',
  'cfgLabel', 'cfgCheck',
  'oledSpec', 'sensorSpec', 'otherSpec',
  'buildIssues', 'status', 'builtBy', 'location', 'remarks'
];

var DEFAULT_COL_WIDTHS = [
  58, 100, 96, 140, 56, 130, 136, 130, 122, 106, 116, 42, 136, 140, 150, 168, 158, 126, 130, 180
];

var DEFAULT_CONFIG_LABELS = ['Recording', 'Laser', 'LRF', '12 Pin LEMO', '16 Pin LEMO'];
var DEFAULT_CONFIG_KEYS = ['cfgRecording', 'cfgLaser', 'cfgLrf', 'cfg12PinLemo', 'cfg16PinLemo'];

var PILL_KEYS = {
  modelName: true,
  oledSpec: true,
  sensorSpec: true,
  buildIssues: false,
  status: true,
  builtBy: true,
  location: true
};

var MONO_KEYS = {
  slNo: true,
  date: true,
  workOrder: true,
  qty: true,
  boardNumbers: true,
  tuveNumbers: true,
  unitSlNo: true,
  workAuthNo: true,
  tenderNo: true
};

var LEFT_ALIGN_KEYS = {
  otherSpec: true,
  buildIssues: true,
  remarks: true,
  cfgLabel: true
};

var BOLD_KEYS = {
  slNo: true,
  workOrder: true,
  qty: true
};

function normalizeHeader_(header) {
  return String(header || '').replace(/\s+/g, ' ').trim().toLowerCase();
}

function isExcludedColumn_(header) {
  return !!EXCLUDED_COLUMNS[normalizeHeader_(header)];
}

function jsonOut_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

function getTargetSheet_(tabName, spreadsheetId) {
  var ss = spreadsheetId ? SpreadsheetApp.openById(spreadsheetId) : SpreadsheetApp.getActiveSpreadsheet();
  var name = tabName || 'UnitRecords';
  var sheet = ss.getSheetByName(name);
  if (!sheet) sheet = ss.insertSheet(name);
  return { ss: ss, sheet: sheet };
}

function ensureSheetSize_(sheet, minRows, minCols) {
  var maxRows = sheet.getMaxRows();
  if (maxRows < minRows) sheet.insertRowsAfter(maxRows, minRows - maxRows);
  var maxCols = sheet.getMaxColumns();
  if (maxCols < minCols) sheet.insertColumnsAfter(maxCols, minCols - maxCols);
}

function splitLines_(val) {
  return String(val || '').split(/\r?\n/).map(function(s) { return s.trim(); }).filter(Boolean);
}

function toBool_(val) {
  if (val === true) return true;
  if (val === false || val === null || val === undefined) return false;
  var s = String(val).trim().toLowerCase();
  return s === 'true' || s === 'yes' || s === '1' || s === 'x' || s === '✓' || s === '☑';
}

function formatCellValue_(val, tz) {
  if (val === null || val === undefined) return '';
  if (Object.prototype.toString.call(val) === '[object Date]' && !isNaN(val.getTime())) {
    return Utilities.formatDate(val, tz, 'dd/MM/yyyy');
  }
  return String(val).trim();
}

function makeStyleRow_(cols, fill) {
  var arr = new Array(cols);
  for (var i = 0; i < cols; i++) arr[i] = fill;
  return arr;
}

function applyStyledSheet_(sheet, body) {
  var records = body.records || [];
  var design = body.design || {};
  var palette = body.palette || {};
  var options = body.options || {};

  var rawHeaders = body.displayHeaders || DEFAULT_HEADERS;
  var rawKeys = body.fieldKeys || DEFAULT_FIELD_KEYS;
  var rawWidths = body.columnWidths || DEFAULT_COL_WIDTHS;

  var headers = [];
  var fieldKeys = [];
  var colWidths = [];
  for (var hc = 0; hc < rawHeaders.length; hc++) {
    if (!isExcludedColumn_(rawHeaders[hc])) {
      headers.push(rawHeaders[hc]);
      fieldKeys.push(rawKeys[hc] || '');
      colWidths.push(rawWidths[hc] || 120);
    }
  }

  var numCols = headers.length;
  var useMerged = design.useMergedBlocks !== false;
  var usePills = design.useColoredPills !== false;
  var useDropdowns = design.useDropdowns !== false;
  var freezePanes = design.freezeHeaderAndSlNo !== false;
  var rowHeightPx = design.rowHeightPx || 28;

  var cfgLabels = body.configLabels || DEFAULT_CONFIG_LABELS;
  var cfgKeys = body.configKeys || DEFAULT_CONFIG_KEYS;
  var subRows = useMerged ? cfgLabels.length : 1;

  var headerBg = palette.headerBg || '#FCE5CD';
  var headerFg = palette.headerFg || '#1F2328';
  var rowEvenBg = palette.rowEvenBg || '#FFFFFF';
  var rowOddBg = palette.rowOddBg || '#FAFBFB';
  var textColor = palette.text || '#1F2328';
  var gridLine = palette.gridLine || '#D0D7DE';
  var gridLineStrong = palette.gridLineStrong || '#9AA0A6';
  var tabColor = palette.tabColor || '#137333';

  var cfgLabelIdx = fieldKeys.indexOf('cfgLabel');
  var cfgCheckIdx = fieldKeys.indexOf('cfgCheck');

  var dataRows = records.length * subRows;
  var totalRows = 1 + dataRows;
  ensureSheetSize_(sheet, Math.max(totalRows, 20), numCols);

  if (sheet.getFilter()) sheet.getFilter().remove();
  sheet.clear();
  sheet.getRange(1, 1, sheet.getMaxRows(), sheet.getMaxColumns()).clearDataValidations();
  sheet.setHiddenGridlines(false);
  sheet.setTabColor(tabColor);

  for (var c = 0; c < numCols; c++) {
    sheet.setColumnWidth(c + 1, colWidths[c]);
  }

  // Row 1: Styled Header Row
  var headerRange = sheet.getRange(1, 1, 1, numCols);
  headerRange.setValues([headers]);
  headerRange.setBackground(headerBg);
  headerRange.setFontColor(headerFg);
  headerRange.setFontFamily('Arial');
  headerRange.setFontSize(10);
  headerRange.setFontWeight('bold');
  headerRange.setHorizontalAlignment('center');
  headerRange.setVerticalAlignment('middle');
  headerRange.setWrapStrategy(SpreadsheetApp.WrapStrategy.WRAP);
  sheet.setRowHeight(1, 44);
  if (useMerged && cfgLabelIdx >= 0 && cfgCheckIdx === cfgLabelIdx + 1) {
    sheet.getRange(1, cfgLabelIdx + 1, 1, 2).merge();
  }
  headerRange.setBorder(true, true, true, true, true, true, gridLineStrong, SpreadsheetApp.BorderStyle.SOLID);

  sheet.setFrozenRows(freezePanes ? 1 : 0);
  sheet.setFrozenColumns(freezePanes ? 1 : 0);

  if (records.length === 0) return;

  var values = [];
  var bgs = [];
  var fgs = [];
  var weights = [];
  var families = [];
  var sizes = [];
  var hAligns = [];
  var vAligns = [];
  var wraps = [];
  var numFormats = [];

  for (var rIdx = 0; rIdx < records.length; rIdx++) {
    var r = records[rIdx] || {};
    var styles = r.styles || {};
    var rowBg = (rIdx % 2 === 0) ? rowEvenBg : rowOddBg;
    var boardLines = Array.isArray(r.boardLines) ? r.boardLines : splitLines_(r.boardNumbers);

    for (var s = 0; s < subRows; s++) {
      var valsRow = makeStyleRow_(numCols, '');
      var bgRow = makeStyleRow_(numCols, rowBg);
      var fgRow = makeStyleRow_(numCols, textColor);
      var wtRow = makeStyleRow_(numCols, 'normal');
      var famRow = makeStyleRow_(numCols, 'Arial');
      var szRow = makeStyleRow_(numCols, 10);
      var haRow = makeStyleRow_(numCols, 'center');
      var vaRow = makeStyleRow_(numCols, 'middle');
      var wrRow = makeStyleRow_(numCols, SpreadsheetApp.WrapStrategy.WRAP);
      var nfRow = makeStyleRow_(numCols, '@');

      for (var col = 0; col < numCols; col++) {
        var key = fieldKeys[col];
        if (key === 'boardNumbers') {
          if (useMerged) {
            if (s < subRows - 1) valsRow[col] = boardLines[s] || '';
            else if (boardLines.length > subRows) valsRow[col] = boardLines.slice(subRows - 1).join('\n');
            else valsRow[col] = boardLines[s] || '';
          } else {
            valsRow[col] = boardLines.join('\n');
          }
          famRow[col] = 'Roboto Mono';
          szRow[col] = 9;
        } else if (key === 'cfgLabel') {
          valsRow[col] = useMerged ? (cfgLabels[s] || '') : (r.cfgSummary || '');
          haRow[col] = 'left';
          szRow[col] = 9;
        } else if (key === 'cfgCheck') {
          valsRow[col] = toBool_(r[cfgKeys[s]]);
          nfRow[col] = 'General';
        } else if (s === 0) {
          var v = r[key];
          valsRow[col] = (v === undefined || v === null) ? '' : v;
          if (key === 'slNo' || key === 'qty') nfRow[col] = '0';
          if (MONO_KEYS[key]) famRow[col] = 'Roboto Mono';
          if (BOLD_KEYS[key]) wtRow[col] = 'bold';
          if (key === 'tuveNumbers' || key === 'unitSlNo' || key === 'workAuthNo' || key === 'tenderNo') szRow[col] = 9;
          if (LEFT_ALIGN_KEYS[key]) haRow[col] = 'left';

          if (usePills && styles[key]) {
            var st = styles[key];
            if (st.bg) bgRow[col] = st.bg;
            if (st.fg) fgRow[col] = st.fg;
            if (PILL_KEYS[key]) {
              wtRow[col] = 'bold';
              szRow[col] = 9;
            }
          }
        }
      }

      values.push(valsRow);
      bgs.push(bgRow);
      fgs.push(fgRow);
      weights.push(wtRow);
      families.push(famRow);
      sizes.push(szRow);
      hAligns.push(haRow);
      vAligns.push(vaRow);
      wraps.push(wrRow);
      numFormats.push(nfRow);
    }
  }

  var dataRange = sheet.getRange(2, 1, dataRows, numCols);
  dataRange.setNumberFormats(numFormats);
  dataRange.setValues(values);
  dataRange.setBackgrounds(bgs);
  dataRange.setFontColors(fgs);
  dataRange.setFontWeights(weights);
  dataRange.setFontFamilies(families);
  dataRange.setFontSizes(sizes);
  dataRange.setHorizontalAlignments(hAligns);
  dataRange.setVerticalAlignments(vAligns);
  dataRange.setWrapStrategies(wraps);
  sheet.setRowHeights(2, dataRows, useMerged ? rowHeightPx : Math.max(rowHeightPx + 10, 38));

  dataRange.setBorder(true, true, true, true, true, true, gridLine, SpreadsheetApp.BorderStyle.SOLID);

  if (useMerged && cfgCheckIdx >= 0) {
    var checkboxRule = SpreadsheetApp.newDataValidation().requireCheckbox().build();
    sheet.getRange(2, cfgCheckIdx + 1, dataRows, 1).setDataValidation(checkboxRule);
  }

  if (useMerged) {
    for (var idx = 0; idx < records.length; idx++) {
      var startRow = 2 + idx * subRows;
      for (var mc = 0; mc < numCols; mc++) {
        var mKey = fieldKeys[mc];
        if (mKey !== 'boardNumbers' && mKey !== 'cfgLabel' && mKey !== 'cfgCheck') {
          sheet.getRange(startRow, mc + 1, subRows, 1).merge();
        }
      }
      sheet.getRange(startRow, 1, subRows, numCols)
        .setBorder(true, null, true, null, null, null, gridLineStrong, SpreadsheetApp.BorderStyle.SOLID_MEDIUM);
    }
  }

  if (freezePanes) {
    sheet.getRange(1, 1, totalRows, 1)
      .setBorder(null, true, null, true, null, null, gridLineStrong, SpreadsheetApp.BorderStyle.SOLID_MEDIUM);
  }

  if (useDropdowns) {
    var dropdownSpecs = {
      oledSpec: options.oled,
      sensorSpec: options.sensor,
      status: options.status,
      location: options.location
    };
    for (var dc = 0; dc < numCols; dc++) {
      var dList = dropdownSpecs[fieldKeys[dc]];
      if (Array.isArray(dList) && dList.length > 0) {
        var rule = SpreadsheetApp.newDataValidation()
          .requireValueInList(dList, true)
          .setAllowInvalid(true)
          .build();
        sheet.getRange(2, dc + 1, dataRows, 1).setDataValidation(rule);
      }
    }
  }
}

function readStyledRecords_(values, tz) {
  var headers = values[0].map(normalizeHeader_);
  var colMap = {};
  var cfgLabelCol = -1;
  headers.forEach(function(h, idx) {
    if (isExcludedColumn_(h) || !h) return;
    if (h === 'unit configuration') {
      cfgLabelCol = idx;
    } else {
      colMap[h] = idx;
    }
  });

  function colIdx(names) {
    for (var i = 0; i < names.length; i++) {
      if (colMap[names[i]] !== undefined) return colMap[names[i]];
    }
    return -1;
  }

  var cSlNo = colIdx(['sl no', 'slno']);
  var cDate = colIdx(['date']);
  var cWorkOrder = colIdx(['work order', 'workorder']);
  var cModel = colIdx(['model name', 'modelname']);
  var cQty = colIdx(['qty']);
  var cBoard = colIdx(['board no', 'board numbers', 'boardnumbers']);
  var cTuve = colIdx(['tuve sl no', 'tuve sl n0', 'tuve numbers', 'tuvenumbers']);
  var cUnitSl = colIdx(['unit sl no', 'unitslno']);
  var cWorkAuth = colIdx(['work authorization no', 'work auth no', 'workauthorizationno', 'workauthno']);
  var cTender = colIdx(['tender no.', 'tender no', 'tenderno']);
  var cOled = colIdx(['oled specification', 'oledspec']);
  var cSensor = colIdx(['sensor specification', 'sensorspec']);
  var cOther = colIdx(['other specification', 'otherspec']);
  var cIssues = colIdx(['build issues', 'buildissues']);
  var cStatus = colIdx(['status']);
  var cBuiltBy = colIdx(['unit build by', 'built by', 'builtby']);
  var cLocation = colIdx(['unit location', 'location']);
  var cRemarks = colIdx(['remarks']);

  // Detect checkbox column next to Unit Configuration (if present and empty header)
  var cfgCheckCol = (cfgLabelCol >= 0 && cfgLabelCol + 1 < headers.length && !headers[cfgLabelCol + 1])
    ? cfgLabelCol + 1
    : -1;

  function cell(row, idx) {
    return idx >= 0 && idx < row.length ? formatCellValue_(row[idx], tz) : '';
  }

  var records = [];
  var i = 1;
  while (i < values.length) {
    var row = values[i];
    var slText = cell(row, cSlNo);
    if (!slText) {
      i++;
      continue;
    }

    var end = i + 1;
    while (end < values.length && !cell(values[end], cSlNo)) {
      end++;
    }

    var boardItems = [];
    var cfg = {
      cfgRecording: false,
      cfgNonRecording: false,
      cfgLaser: false,
      cfgLrf: false,
      cfg12PinLemo: false,
      cfg16PinLemo: false
    };

    for (var b = i; b < end; b++) {
      var bRow = values[b];
      if (cBoard >= 0) {
        splitLines_(cell(bRow, cBoard)).forEach(function(line) { boardItems.push(line); });
      }
      if (cfgLabelCol >= 0 && cfgCheckCol >= 0) {
        var lbl = normalizeHeader_(bRow[cfgLabelCol]);
        var checked = toBool_(bRow[cfgCheckCol]);
        if (lbl === 'recording') cfg.cfgRecording = checked;
        else if (lbl === 'non recording') cfg.cfgNonRecording = checked;
        else if (lbl === 'laser') cfg.cfgLaser = checked;
        else if (lbl === 'lrf') cfg.cfgLrf = checked;
        else if (lbl === '12 pin lemo') cfg.cfg12PinLemo = checked;
        else if (lbl === '16 pin lemo') cfg.cfg16PinLemo = checked;
      } else if (cfgLabelCol >= 0 && b === i) {
        // Flat 1-row layout: comma-separated config summary
        String(cell(bRow, cfgLabelCol)).split(',').map(function(s) { return s.trim().toLowerCase(); }).forEach(function(t) {
          if (t === 'recording') cfg.cfgRecording = true;
          else if (t === 'non recording') cfg.cfgNonRecording = true;
          else if (t === 'laser') cfg.cfgLaser = true;
          else if (t === 'lrf') cfg.cfgLrf = true;
          else if (t === '12 pin lemo') cfg.cfg12PinLemo = true;
          else if (t === '16 pin lemo') cfg.cfg16PinLemo = true;
        });
      }
    }

    var parsedSl = parseInt(slText, 10);
    var parsedQty = parseInt(cell(row, cQty), 10);
    var modelName = cell(row, cModel);
    var workOrder = cell(row, cWorkOrder);
    var unitSlNo = cell(row, cUnitSl);

    if (modelName || workOrder || unitSlNo || !isNaN(parsedSl)) {
      records.push({
        slNo: !isNaN(parsedSl) && parsedSl > 0 ? parsedSl : records.length + 1,
        date: cell(row, cDate),
        workOrder: workOrder,
        modelName: modelName,
        qty: !isNaN(parsedQty) && parsedQty > 0 ? parsedQty : 1,
        boardNumbers: boardItems.join('\n'),
        tuveNumbers: cell(row, cTuve),
        unitSlNo: unitSlNo,
        workAuthNo: cell(row, cWorkAuth),
        tenderNo: cell(row, cTender),
        cfgRecording: cfg.cfgRecording,
        cfgNonRecording: cfg.cfgNonRecording,
        cfgLaser: cfg.cfgLaser,
        cfgLrf: cfg.cfgLrf,
        cfg12PinLemo: cfg.cfg12PinLemo,
        cfg16PinLemo: cfg.cfg16PinLemo,
        oledSpec: cell(row, cOled),
        sensorSpec: cell(row, cSensor),
        otherSpec: cell(row, cOther),
        buildIssues: cell(row, cIssues),
        status: cell(row, cStatus),
        builtBy: cell(row, cBuiltBy),
        location: cell(row, cLocation),
        remarks: cell(row, cRemarks)
      });
    }

    i = end;
  }
  return records;
}

function doPost(e) {
  var lock = LockService.getScriptLock();
  try {
    lock.waitLock(15000);
    var body = JSON.parse((e.postData && e.postData.contents) || '{}');
    var target = getTargetSheet_(body.tabName, body.spreadsheetId);
    applyStyledSheet_(target.sheet, body);
    SpreadsheetApp.flush();
    return jsonOut_({ ok: true, count: (body.records || []).length });
  } catch (err) {
    return jsonOut_({ ok: false, error: String(err && err.message ? err.message : err) });
  } finally {
    try { lock.releaseLock(); } catch (ignore) {}
  }
}

function doGet(e) {
  try {
    var params = (e && e.parameter) || {};
    var target = getTargetSheet_(params.tabName, params.spreadsheetId);
    var values = target.sheet.getDataRange().getValues();
    if (values.length <= 1) {
      return jsonOut_({ ok: true, records: [] });
    }
    var tz = target.ss.getSpreadsheetTimeZone();
    var normHeaders = values[0].map(normalizeHeader_);
    var isStyled = normHeaders.indexOf('sl no') >= 0 || normHeaders.indexOf('unit configuration') >= 0;
    if (isStyled) {
      return jsonOut_({ ok: true, records: readStyledRecords_(values, tz) });
    }
    // Legacy flat sheet fallback
    var rawHeaders = values[0];
    var records = values.slice(1).filter(function(row) {
      return row.some(function(cell) { return String(cell).trim() !== ''; });
    }).map(function(row) {
      var obj = {};
      rawHeaders.forEach(function(h, idx) {
        if (!isExcludedColumn_(h)) obj[String(h)] = row[idx];
      });
      return obj;
    });
    return jsonOut_({ ok: true, records: records });
  } catch (err) {
    return jsonOut_({ ok: false, error: String(err && err.message ? err.message : err) });
  }
}"""
    }
}
