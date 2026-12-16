package com.azimulkabir.actua.data.reports

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream

internal data class DashboardTemplate(
    val name: String,
    val widgets: List<DashboardWidgetRow>,
    val reports: List<SavedReportRow>,
    val unmatchedReferences: Int = 0,
)

/** A versioned file containing report definitions and only the names of entities they reference. */
internal object DashboardTemplateJson {
    private const val FORMAT = "actua-dashboard"
    private const val MAX_BYTES = 1024 * 1024
    private const val MAX_WIDGETS = 100

    fun encode(template: DashboardTemplate, references: Map<String, List<String>>): String {
        require(template.widgets.size <= MAX_WIDGETS)
        val used = JSONObject()
        val widgets = JSONArray()
        val reports = JSONArray()
        fun retainReference(value: String): String {
            references[value]?.let { used.put(value, JSONArray(it)) }
            return value
        }
        template.widgets.forEach { widget ->
            val meta = widget.metaJson?.let(::JSONObject)?.let { original ->
                if (widget.type == "custom-report" || widget.type == "markdown-card") original
                else remapObject(original, ::retainReference)
            }
            widgets.put(JSONObject().put("type", widget.type).put("meta", meta ?: JSONObject.NULL)
                .put("x", widget.x).put("y", widget.y).put("width", widget.width).put("height", widget.height))
        }
        template.reports.forEach { report -> reports.put(remapObject(encodeReport(report), ::retainReference)) }
        return JSONObject().put("format", FORMAT).put("version", 1).put("name", template.name)
            .put("widgets", widgets).put("reports", reports).put("references", used).toString()
            .also { require(it.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) }
    }

    fun read(input: InputStream, destination: Map<String, List<String>>): DashboardTemplate {
        val bytes = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= MAX_BYTES)
            bytes.write(buffer, 0, count)
        }
        val root = JSONObject(bytes.toString(Charsets.UTF_8.name()))
        require(root.getString("format") == FORMAT && root.getInt("version") == 1)
        val name = root.getString("name").trim()
        require(name.isNotEmpty())
        val source = root.getJSONObject("references")
        val byName = destination.entries.groupBy({ it.value }, { it.key })
        val unmatched = mutableSetOf<String>()
        val replacements = source.keys().asSequence().associateWith { id ->
            val encoded = source.getJSONArray(id)
            val key = (0 until encoded.length()).map(encoded::getString)
            if (destination[id] == key) id else byName[key]?.singleOrNull() ?: id.also { unmatched.add(it) }
        }
        fun remap(value: String) = replacements[value] ?: value
        val widgets = root.getJSONArray("widgets")
        val reports = root.getJSONArray("reports")
        require(widgets.length() <= MAX_WIDGETS && reports.length() <= widgets.length())
        val saved = (0 until reports.length()).map { decodeReport(remapObject(reports.getJSONObject(it), ::remap)) }
        val reportIds = saved.map { it.id }.toSet()
        require(reportIds.size == saved.size && reportIds.none(String::isBlank))
        val cards = (0 until widgets.length()).map { index ->
            val widget = widgets.getJSONObject(index)
            val type = widget.getString("type").also { require(it.isNotBlank()) }
            val meta = if (widget.isNull("meta")) null else widget.getJSONObject("meta")
            val mapped = if (type == "custom-report") {
                require(meta?.optString("id") in reportIds)
                meta
            } else if (type == "markdown-card") meta
            else meta?.let { remapObject(it, ::remap) }
            DashboardWidgetRow("", type, mapped?.toString(),
                width = widget.getInt("width").also { require(it in 1..12) },
                height = widget.getInt("height").also { require(it in 1..10_000) },
                x = widget.getInt("x").also { require(it in 0..11) },
                y = widget.getInt("y").also { require(it in 0..1_000_000) })
        }
        return DashboardTemplate(name, cards, saved, unmatched.size)
    }

    private fun remapObject(json: JSONObject, remap: (String) -> String, depth: Int = 0): JSONObject {
        require(depth < 32)
        return JSONObject().apply {
            json.keys().forEach { key ->
                val value = json.get(key)
                // Summary cards can store their condition settings as a JSON-encoded string.
                val embedded = (value as? String)?.takeIf { key == "content" && it.startsWith("{") }
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                put(key, if (embedded != null) remapObject(embedded, remap, depth + 1).toString()
                    else remapValue(value, remap, depth + 1))
            }
        }
    }

    private fun remapValue(value: Any, remap: (String) -> String, depth: Int): Any {
        require(depth < 32)
        return when (value) {
            is JSONObject -> remapObject(value, remap, depth)
            is JSONArray -> JSONArray().apply {
                for (index in 0 until value.length()) put(remapValue(value.get(index), remap, depth + 1))
            }
            is String -> remap(value)
            else -> value
        }
    }

    private fun encodeReport(report: SavedReportRow) = JSONObject()
        .put("id", report.id).put("name", report.name)
        .put("startDate", report.startDate).put("endDate", report.endDate)
        .put("dateStatic", report.dateStatic).put("dateRange", report.dateRange)
        .put("groupBy", report.groupBy).put("balanceType", report.balanceType)
        .put("showOffBudget", report.showOffBudget).put("showHidden", report.showHidden)
        .put("showUncategorized", report.showUncategorized)
        .put("selectedCategories", report.selectedCategories?.let(::JSONArray))
        .put("graphType", report.graphType).put("conditions", report.conditions?.let(::JSONArray))
        .put("conditionsOp", report.conditionsOp).put("interval", report.interval).put("mode", report.mode)
        .put("includeCurrent", report.includeCurrent).put("sortBy", report.sortBy)
        .put("showEmpty", report.showEmpty).put("trimIntervals", report.trimIntervals)
        .put("metadata", report.metadata?.let(::JSONObject)).put("showTrendLines", report.showTrendLines)

    private fun decodeReport(json: JSONObject) = with(json) {
        fun string(key: String) = if (isNull(key)) null else getString(key)
        SavedReportRow(
            id = getString("id"), name = getString("name"), startDate = string("startDate"),
            endDate = string("endDate"), dateStatic = getBoolean("dateStatic"), dateRange = string("dateRange"),
            groupBy = getString("groupBy"), balanceType = getString("balanceType"),
            showOffBudget = getBoolean("showOffBudget"), showHidden = getBoolean("showHidden"),
            showUncategorized = getBoolean("showUncategorized"), selectedCategories = optJSONArray("selectedCategories")?.toString(),
            graphType = getString("graphType"), conditions = optJSONArray("conditions")?.toString(),
            conditionsOp = string("conditionsOp"), interval = getString("interval"), mode = getString("mode"),
            includeCurrent = getBoolean("includeCurrent"), sortBy = getString("sortBy"),
            showEmpty = getBoolean("showEmpty"), trimIntervals = getBoolean("trimIntervals"),
            metadata = optJSONObject("metadata")?.toString(), showTrendLines = getBoolean("showTrendLines"),
        )
    }
}
