package io.github.trysac.sre_runbooks_slo

/**
 * Formats a [ValidationReport] deterministically as JSON or Markdown.
 */
public object ReportFormatter {
    /**
     * Renders [report] according to [format].
     */
    public fun format(
        report: ValidationReport,
        format: OutputFormat,
    ): String =
        when (format) {
            OutputFormat.JSON -> toJson(report)
            OutputFormat.MD -> toMarkdown(report)
        }

    /**
     * Renders [report] as deterministic, pretty-printed JSON.
     */
    public fun toJson(report: ValidationReport): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"service\": \"").append(escapeJson(report.service)).append("\",\n")
        sb.append("  \"valid\": ").append(report.valid).append(",\n")
        if (report.findings.isEmpty()) {
            sb.append("  \"findings\": []\n")
        } else {
            sb.append("  \"findings\": [\n")
            for ((index, f) in report.findings.withIndex()) {
                sb.append("    {\n")
                sb.append("      \"rule_id\": \"").append(escapeJson(f.ruleId)).append("\",\n")
                sb.append("      \"severity\": \"").append(escapeJson(f.severity)).append("\",\n")
                sb.append("      \"file\": \"").append(escapeJson(f.file)).append("\",\n")
                sb.append("      \"line\": ").append(f.line).append(",\n")
                sb.append("      \"message\": \"").append(escapeJson(f.message)).append("\"\n")
                sb.append("    }")
                if (index < report.findings.size - 1) sb.append(",")
                sb.append("\n")
            }
            sb.append("  ]\n")
        }
        sb.append("}\n")
        return sb.toString()
    }

    /**
     * Renders [report] as a deterministic Markdown summary table.
     */
    public fun toMarkdown(report: ValidationReport): String {
        val sb = StringBuilder()
        sb.append("# SLO Validation Report: `").append(report.service).append("`\n\n")
        sb.append("- **Status**: ").append(if (report.valid) "PASS" else "FAIL").append("\n")
        sb.append("- **Findings**: ").append(report.findings.size).append("\n\n")
        if (report.findings.isNotEmpty()) {
            sb.append("| Rule | Severity | Location | Message |\n")
            sb.append("| --- | --- | --- | --- |\n")
            for (f in report.findings) {
                sb
                    .append("| `")
                    .append(f.ruleId)
                    .append("` | ")
                    .append(f.severity)
                    .append(" | `")
                    .append(f.file)
                    .append(":")
                    .append(f.line)
                    .append("` | ")
                    .append(f.message.replace("|", "\\|"))
                    .append(" |\n")
            }
        }
        return sb.toString()
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
