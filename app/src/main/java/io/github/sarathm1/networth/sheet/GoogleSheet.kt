package io.github.sarathm1.networth.sheet

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private const val SHEETS = "https://sheets.googleapis.com/v4/spreadsheets"

/** The Sheets API refuses en_IN; British English gives English month names and day-first dates. */
private const val LOCALE = "en_GB"

/** Indian grouping: ₹1,23,45,678. Sheets allows two conditions, which covers lakhs and crores. */
private const val RUPEES = "[>=10000000]\"₹\"#\\,##\\,##\\,##0;[>=100000]\"₹\"#\\,##\\,##0;\"₹\"#,##0"

/** The real Sheet, over the Sheets and Drive REST APIs. [tag] marks the file as this app's (ADR 0002). */
class GoogleSheet(private val google: GoogleAccess, private val tag: String) : SheetGateway {
    override suspend fun create(title: String): String {
        val created = JSONObject(google.call("POST", SHEETS, JSONObject().put("properties",
            JSONObject().put("title", title).put("locale", LOCALE).put("timeZone", "Asia/Kolkata"))
            .put("sheets", JSONArray().put(JSONObject().put("properties", JSONObject().put("title", "Overview"))))))
        return created.getString("spreadsheetId").also { claim(it) }
    }

    override suspend fun check(sheetId: String): SheetCheck {
        val file = try {
            JSONObject(google.call("GET", "https://www.googleapis.com/drive/v3/files/$sheetId?fields=trashed"))
        } catch (e: GoogleRefused) {
            if (e.code == 404) return SheetCheck.Missing else throw e
        }
        if (file.optBoolean("trashed")) return SheetCheck.Trashed
        val values = try {
            JSONObject(google.call("GET", "$SHEETS/$sheetId/values/Meta!A2:B50")).optJSONArray("values")
        } catch (e: GoogleRefused) {
            if (e.code == 400) return SheetCheck.Found(emptyMap()) else throw e // no Meta tab yet
        }
        val rows = values?.let { a -> (0 until a.length()).map(a::getJSONArray) }.orEmpty()
        return SheetCheck.Found(rows.filter { it.length() >= 2 }.associate { it.getString(0) to it.getString(1) })
    }

    override suspend fun name(sheetId: String): String =
        JSONObject(google.call("GET", "https://www.googleapis.com/drive/v3/files/$sheetId?fields=name")).getString("name")

    override suspend fun untrash(sheetId: String) {
        google.call("PATCH", "https://www.googleapis.com/drive/v3/files/$sheetId?fields=id", JSONObject().put("trashed", false))
    }

    override suspend fun claim(sheetId: String) {
        google.call("PATCH", "https://www.googleapis.com/drive/v3/files/$sheetId?fields=id", JSONObject().put("appProperties", JSONObject().put("networth", tag)))
    }

    override suspend fun find(): String? {
        val q = "appProperties has { key='networth' and value='$tag' } and trashed = false and mimeType = 'application/vnd.google-apps.spreadsheet'"
        val url = "https://www.googleapis.com/drive/v3/files?q=${URLEncoder.encode(q, "UTF-8")}&orderBy=createdTime%20desc&pageSize=1&fields=files(id)"
        return JSONObject(google.call("GET", url)).optJSONArray("files").objects().firstOrNull()?.getString("id")
    }

    override suspend fun write(sheetId: String, tabs: List<Tab>) {
        val existing = JSONObject(google.call("GET", "$SHEETS/$sheetId?fields=sheets(properties(sheetId,title),protectedRanges(protectedRangeId),charts(chartId))"))
            .optJSONArray("sheets").objects()
        val ids = existing.associate { it.getJSONObject("properties").let { p -> p.getString("title") to p.getInt("sheetId") } }.toMutableMap()
        val charts = existing.mapNotNull { s -> s.optJSONArray("charts")?.optJSONObject(0)?.let { s.getJSONObject("properties").getInt("sheetId") to it.getInt("chartId") } }.toMap()
        val protected = existing.filter { it.optJSONArray("protectedRanges")?.length() ?: 0 > 0 }.map { it.getJSONObject("properties").getInt("sheetId") }.toSet()
        val requests = JSONArray()
        var next = (ids.values.maxOrNull() ?: 0) + 1
        tabs.forEachIndexed { index, tab ->
            val width = tab.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            val height = maxOf(tab.rows.size + 1, tab.minRows)
            // A chart sits in spare columns beside the table, which nothing is ever written to.
            val grid = JSONObject().put("rowCount", height).put("columnCount", if (tab.netWorthChart) width + CHART_COLUMNS else width)
                .put("frozenRowCount", tab.frozenRows).put("frozenColumnCount", tab.frozenColumns)
            val sheet = ids[tab.name] ?: next++.also { ids[tab.name] = it; requests.put(JSONObject().put("addSheet", JSONObject().put("properties", JSONObject().put("sheetId", it).put("title", tab.name)))) }
            requests.put(JSONObject().put("updateSheetProperties", JSONObject()
                .put("properties", JSONObject().put("sheetId", sheet).put("index", index).put("hidden", tab.hidden).put("gridProperties", grid))
                .put("fields", "index,hidden,gridProperties(rowCount,columnCount,frozenRowCount,frozenColumnCount)")))
            // Every cell of the grid is written, blanks included, so nothing from an earlier push survives.
            val rows = JSONArray()
            (tab.rows + List(height - tab.rows.size) { emptyList() }).forEachIndexed { r, row ->
                val header = r == tab.frozenRows - 1
                rows.put(JSONObject().put("values", JSONArray((0 until width).map { c -> cell(row.getOrNull(c) ?: Cell.Empty, header) })))
            }
            requests.put(JSONObject().put("updateCells", JSONObject().put("rows", rows).put("fields", "userEnteredValue,userEnteredFormat")
                .put("start", JSONObject().put("sheetId", sheet).put("rowIndex", 0).put("columnIndex", 0))))
            // An existing chart gets its spec set again, so a fix to it reaches Sheets that already have one.
            if (tab.netWorthChart) {
                val spec = netWorthChartSpec(sheet, header = tab.frozenRows - 1, rows = height)
                requests.put(charts[sheet]?.let { id -> JSONObject().put("updateChartSpec", JSONObject().put("chartId", id).put("spec", spec)) }
                    ?: JSONObject().put("addChart", JSONObject().put("chart", JSONObject().put("spec", spec).put("position", netWorthChartPosition(sheet, header = tab.frozenRows - 1, beside = width)))))
            }
            if (sheet !in protected) requests.put(JSONObject().put("addProtectedRange", JSONObject().put("protectedRange", JSONObject()
                .put("range", JSONObject().put("sheetId", sheet)).put("warningOnly", true).put("description", "Written by the NetWorth app: edits are overwritten"))))
        }
        google.call("POST", "$SHEETS/$sheetId:batchUpdate", JSONObject().put("requests", requests))
    }

    override suspend fun read(sheetId: String): Map<String, List<List<Cell>>> {
        val sheets = JSONObject(google.call("GET", "$SHEETS/$sheetId?includeGridData=true&fields=sheets(properties(title),data(rowData(values(effectiveValue))))"))
            .optJSONArray("sheets").objects()
        return sheets.associate { s ->
            s.getJSONObject("properties").getString("title") to s.optJSONArray("data").objects().flatMap { it.optJSONArray("rowData").objects() }.map { row ->
                row.optJSONArray("values").objects().map { v ->
                    val value = v.optJSONObject("effectiveValue")
                    when {
                        value == null -> Cell.Empty
                        value.has("numberValue") -> Cell.Raw(value.getDouble("numberValue"))
                        value.has("stringValue") -> Cell.Text(value.getString("stringValue"))
                        value.has("boolValue") -> Cell.Text(value.getBoolean("boolValue").toString())
                        else -> Cell.Empty
                    }
                }
            }
        }
    }
}

private const val CHART_COLUMNS = 10

/**
 * One line chart of Month against Net worth over a fixed range. Months are dates, so Sheets draws them as a time
 * axis in date order, oldest on the left, although rows are newest first: the domain must not be reversed.
 * Blank rows past the data aren't plotted.
 */
private fun netWorthChartSpec(sheet: Int, header: Int, rows: Int): JSONObject {
    fun column(c: Int) = JSONObject().put("sourceRange", JSONObject().put("sources", JSONArray().put(JSONObject()
        .put("sheetId", sheet).put("startRowIndex", header).put("endRowIndex", rows).put("startColumnIndex", c).put("endColumnIndex", c + 1))))
    return JSONObject().put("title", "Household net worth").put("hiddenDimensionStrategy", "SKIP_HIDDEN_ROWS_AND_COLUMNS")
        .put("basicChart", JSONObject().put("chartType", "LINE").put("legendPosition", "NO_LEGEND").put("headerCount", 1)
            .put("axis", JSONArray().put(JSONObject().put("position", "BOTTOM_AXIS")).put(JSONObject().put("position", "LEFT_AXIS")))
            .put("domains", JSONArray().put(JSONObject().put("domain", column(0))))
            .put("series", JSONArray().put(JSONObject().put("series", column(1)).put("targetAxis", "LEFT_AXIS"))))
}

/** Beside the table, in spare columns, so the chart covers no values. */
private fun netWorthChartPosition(sheet: Int, header: Int, beside: Int): JSONObject = JSONObject().put("overlayPosition", JSONObject()
    .put("anchorCell", JSONObject().put("sheetId", sheet).put("rowIndex", header).put("columnIndex", beside + 1))
    .put("widthPixels", 600).put("heightPixels", 320))

private fun cell(cell: Cell, header: Boolean): JSONObject {
    val format = JSONObject()
    if (header) format.put("textFormat", JSONObject().put("bold", true))
    fun number(n: Number, type: String? = null, pattern: String? = null): JSONObject {
        if (type != null) format.put("numberFormat", JSONObject().put("type", type).put("pattern", pattern))
        return JSONObject().put("numberValue", n)
    }
    val value: JSONObject? = when (cell) {
        Cell.Empty -> null
        is Cell.Text -> JSONObject().put("stringValue", cell.text)
        is Cell.Number -> number(cell.number)
        is Cell.Rupees -> number(cell.rupees, "NUMBER", RUPEES)
        is Cell.Month -> number(serial(cell.month.atDay(1)), "DATE", "mmm yyyy")
        is Cell.Date -> number(serial(cell.date), "DATE", "d mmm yyyy")
        is Cell.Percent -> number(cell.percent / 100.0, "PERCENT", "0%")
        is Cell.Raw -> number(cell.number)
    }
    return JSONObject().apply { value?.let { put("userEnteredValue", it) }; put("userEnteredFormat", format) }
}

private fun JSONArray?.objects(): List<JSONObject> = this?.let { a -> (0 until a.length()).map(a::getJSONObject) }.orEmpty()
