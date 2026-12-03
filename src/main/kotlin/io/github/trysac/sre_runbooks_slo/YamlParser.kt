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
        val lines = yaml.lines()
        var service = ""
        var objectiveRaw: String? = null
        var window = "30d"
        var owner = ""
        var runbookDir = "runbooks"
        var good = ""
        var total = ""
        val lineMap = mutableMapOf<String, Int>()
        val alerts = mutableListOf<AlertSpec>()

        var section = ""
        var currentAlert: MutableMap<String, String>? = null
        var currentAlertLine = 1

        for ((idx, rawLine) in lines.withIndex()) {
            val lineNum = idx + 1
            if (rawLine.contains('\t')) {
                throw UsageException("MALFORMED_YAML", "Tabs are not allowed in YAML at line $lineNum")
            }
            val stripped = stripComment(rawLine)
            if (stripped.isBlank()) continue

            val indent = stripped.indexOfFirst { !it.isWhitespace() }
            if (indent / 2 > MAX_DEPTH) {
                throw UsageException("MAX_DEPTH_EXCEEDED", "YAML nesting exceeds max depth at line $lineNum")
            }
            val trimmed = stripped.trim()
            if (trimmed == "---") continue

            if (indent == 0) {
                flushAlert(currentAlert, currentAlertLine, alerts)
                currentAlert = null
                val (key, value) = splitKeyValue(trimmed, lineNum)
                lineMap[key] = lineNum
                if (value.isEmpty()) {
                    section = key
                } else {
                    section = ""
                    when (key) {
                        "service" -> service = unquote(value)
                        "objective" -> objectiveRaw = unquote(value)
                        "window" -> window = unquote(value)
                        "owner" -> owner = unquote(value)
                        "runbook_dir" -> runbookDir = unquote(value)
                    }
                }
            } else if (section == "sli") {
                val (key, value) = splitKeyValue(trimmed, lineNum)
                lineMap["sli.$key"] = lineNum
                when (key) {
                    "good" -> good = unquote(value)
                    "total" -> total = unquote(value)
                }
            } else if (section == "alerts") {
                if (trimmed.startsWith("- ")) {
                    flushAlert(currentAlert, currentAlertLine, alerts)
                    currentAlert = mutableMapOf()
                    currentAlertLine = lineNum
                    val afterDash = trimmed.removePrefix("- ").trim()
                    if (afterDash.isNotEmpty()) {
                        val (k, v) = splitKeyValue(afterDash, lineNum)
                        currentAlert[k] = unquote(v)
                    }
                } else {
                    val map =
                        currentAlert
                            ?: throw UsageException("MALFORMED_YAML", "Unexpected list property at line $lineNum")
                    val (k, v) = splitKeyValue(trimmed, lineNum)
                    map[k] = unquote(v)
                }
            } else {
                throw UsageException("MALFORMED_YAML", "Unexpected indentation at line $lineNum")
            }
        }
        flushAlert(currentAlert, currentAlertLine, alerts)

        if (service.isBlank()) {
            throw UsageException("MISSING_SERVICE", "Missing required 'service' field in SLO YAML")
        }
        val parsedObjective =
            objectiveRaw?.toDoubleOrNull()
                ?: throw UsageException("INVALID_OBJECTIVE", "Missing or non-numeric 'objective' field in SLO YAML")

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

    private fun checkLimits(yaml: String) {
        if (yaml.length > MAX_INPUT_CHARS) {
            throw UsageException("INPUT_TOO_LARGE", "Input length ${yaml.length} exceeds limit $MAX_INPUT_CHARS")
        }
        if (yaml.trim().isEmpty()) {
            throw UsageException("EMPTY_YAML", "YAML input is empty")
        }
    }

    private fun flushAlert(
        currentAlert: MutableMap<String, String>?,
        line: Int,
        out: MutableList<AlertSpec>,
    ) {
        if (currentAlert != null && currentAlert.isNotEmpty()) {
            out.add(
                AlertSpec(
                    alert = currentAlert["alert"] ?: "UnnamedAlert",
                    expr = currentAlert["expr"] ?: "",
                    severity = currentAlert["severity"] ?: "",
                    runbook = currentAlert["runbook"] ?: "",
                    line = line,
                ),
            )
        }
    }

    private fun stripComment(line: String): String {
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

    private fun splitKeyValue(
        trimmed: String,
        lineNum: Int,
    ): Pair<String, String> {
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx <= 0) {
            throw UsageException("MALFORMED_YAML", "Expected 'key: value' at line $lineNum")
        }
        val key = trimmed.substring(0, colonIdx).trim()
        val value = trimmed.substring(colonIdx + 1).trim()
        if (key.isEmpty() || key.contains(' ')) {
            throw UsageException("MALFORMED_YAML", "Invalid key '$key' at line $lineNum")
        }
        return key to value
    }

    private fun unquote(value: String): String {
        if (value.length >= 2) {
            if ((value.startsWith('"') && value.endsWith('"')) ||
                (value.startsWith('\'') && value.endsWith('\''))
            ) {
                return value.substring(1, value.length - 1)
            }
        }
        if ((value.startsWith('"') && !value.endsWith('"')) ||
            (value.startsWith('\'') && !value.endsWith('\''))
        ) {
            throw UsageException("MALFORMED_YAML", "Unclosed quote in value")
        }
        return value
    }
}
