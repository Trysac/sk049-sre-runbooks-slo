package io.github.trysac.sre_runbooks_slo

/**
 * Minimal, deterministic YAML parser for `slo.yaml` and Prometheus `rules.yaml` files.
 * Enforces input size and nesting limits without external dependencies.
 */
public object YamlParser {
    /** Maximum allowed YAML input size in characters (256 KiB). */
    public const val MAX_INPUT_CHARS: Int = 262_144

    /** Maximum allowed indentation depth. */
    public const val MAX_DEPTH: Int = 16

    /**
     * Parses an [SloSpec] from YAML text.
     *
     * @throws UsageException if the input exceeds size limits or contains malformed YAML.
     */
    public fun parseSlo(yaml: String): SloSpec {
        checkLimits(yaml)
        val state = SloParseState()
        for ((idx, rawLine) in yaml.lines().withIndex()) {
            state.accept(rawLine, idx + 1)
        }
        return state.build()
    }

    private fun checkLimits(yaml: String) {
        if (yaml.length > MAX_INPUT_CHARS) {
            usageError("INPUT_TOO_LARGE", "Input length ${yaml.length} exceeds limit $MAX_INPUT_CHARS")
        }
        if (yaml.trim().isEmpty()) {
            usageError("EMPTY_YAML", "YAML input is empty")
        }
    }

    internal fun stripComment(line: String): String {
        var inSingle = false
        var inDouble = false
        for (i in line.indices) {
            val c = line[i]
            if (c == '\'' && !inDouble) inSingle = !inSingle
            if (c == '"' && !inSingle) inDouble = !inDouble
            if (c == '#' && !inSingle && !inDouble) {
                return line.substring(0, i)
            }
        }
        return line
    }

    internal fun splitKeyValue(
        trimmed: String,
        lineNum: Int,
    ): Pair<String, String> {
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx <= 0) {
            usageError("MALFORMED_YAML", "Expected 'key: value' at line $lineNum")
        }
        val key = trimmed.substring(0, colonIdx).trim()
        val value = trimmed.substring(colonIdx + 1).trim()
        if (key.isEmpty() || key.contains(' ')) {
            usageError("MALFORMED_YAML", "Invalid key '$key' at line $lineNum")
        }
        return key to value
    }

    internal fun unquote(value: String): String {
        val quote = value.firstOrNull()?.takeIf { it == '"' || it == '\'' } ?: return value
        if (value.last() != quote) {
            usageError("MALFORMED_YAML", "Unclosed quote in value")
        }
        return if (value.length >= 2) value.substring(1, value.length - 1) else value
    }
}

/** Mutable accumulator that turns `slo.yaml` lines into an [SloSpec]. */
private class SloParseState {
    private var service = ""
    private var objectiveRaw: String? = null
    private var window = "30d"
    private var owner = ""
    private var runbookDir = "runbooks"
    private var good = ""
    private var total = ""
    private val lineMap = mutableMapOf<String, Int>()
    private val alerts = mutableListOf<AlertSpec>()
    private var section = ""
    private var currentAlert: MutableMap<String, String>? = null
    private var currentAlertLine = 1

    fun accept(
        rawLine: String,
        lineNum: Int,
    ) {
        if (rawLine.contains('\t')) {
            usageError("MALFORMED_YAML", "Tabs are not allowed in YAML at line $lineNum")
        }
        val stripped = YamlParser.stripComment(rawLine)
        if (stripped.isBlank()) return
        val indent = stripped.indexOfFirst { !it.isWhitespace() }
        if (indent / 2 > YamlParser.MAX_DEPTH) {
            usageError("MAX_DEPTH_EXCEEDED", "YAML nesting exceeds max depth at line $lineNum")
        }
        val trimmed = stripped.trim()
        when {
            trimmed == "---" -> Unit
            indent == 0 -> topLevel(trimmed, lineNum)
            section == "sli" -> sliLine(trimmed, lineNum)
            section == "alerts" -> alertLine(trimmed, lineNum)
            else -> usageError("MALFORMED_YAML", "Unexpected indentation at line $lineNum")
        }
    }

    fun build(): SloSpec {
        flushAlert()
        if (service.isBlank()) {
            usageError("MISSING_SERVICE", "Missing required 'service' field in SLO YAML")
        }
        val parsedObjective =
            objectiveRaw?.toDoubleOrNull()
                ?: usageError("INVALID_OBJECTIVE", "Missing or non-numeric 'objective' field in SLO YAML")
        return SloSpec(
            service = service,
            objective = parsedObjective,
            window = window,
            owner = owner,
            sli =
                SliQueries(
                    good = good,
                    total = total,
                    goodLine = lineMap["sli.good"] ?: (lineMap["sli"] ?: 1),
                    totalLine = lineMap["sli.total"] ?: (lineMap["sli"] ?: 1),
                ),
            runbookDir = runbookDir,
            alerts = alerts.toList(),
            lines = lineMap.toMap(),
        )
    }

    private fun topLevel(
        trimmed: String,
        lineNum: Int,
    ) {
        flushAlert()
        val (key, value) = YamlParser.splitKeyValue(trimmed, lineNum)
        lineMap[key] = lineNum
        section = if (value.isEmpty()) key else ""
        if (value.isNotEmpty()) assignScalar(key, YamlParser.unquote(value))
    }

    private fun assignScalar(
        key: String,
        value: String,
    ) {
        when (key) {
            "service" -> service = value
            "objective" -> objectiveRaw = value
            "window" -> window = value
            "owner" -> owner = value
            "runbook_dir" -> runbookDir = value
        }
    }

    private fun sliLine(
        trimmed: String,
        lineNum: Int,
    ) {
        val (key, value) = YamlParser.splitKeyValue(trimmed, lineNum)
        lineMap["sli.$key"] = lineNum
        when (key) {
            "good" -> good = YamlParser.unquote(value)
            "total" -> total = YamlParser.unquote(value)
        }
    }

    private fun alertLine(
        trimmed: String,
        lineNum: Int,
    ) {
        if (trimmed.startsWith("- ")) {
            flushAlert()
            val fresh = mutableMapOf<String, String>()
            currentAlert = fresh
            currentAlertLine = lineNum
            val afterDash = trimmed.removePrefix("- ").trim()
            if (afterDash.isNotEmpty()) {
                val (k, v) = YamlParser.splitKeyValue(afterDash, lineNum)
                fresh[k] = YamlParser.unquote(v)
            }
        } else {
            val map =
                currentAlert
                    ?: usageError("MALFORMED_YAML", "Unexpected list property at line $lineNum")
            val (k, v) = YamlParser.splitKeyValue(trimmed, lineNum)
            map[k] = YamlParser.unquote(v)
        }
    }

    private fun flushAlert() {
        val pending = currentAlert
        currentAlert = null
        if (pending != null && pending.isNotEmpty()) {
            alerts.add(
                AlertSpec(
                    alert = pending["alert"] ?: "UnnamedAlert",
                    expr = pending["expr"] ?: "",
                    severity = pending["severity"] ?: "",
                    runbook = pending["runbook"] ?: "",
                    line = currentAlertLine,
                ),
            )
        }
    }
}
