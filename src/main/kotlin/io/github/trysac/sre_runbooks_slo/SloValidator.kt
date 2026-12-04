package io.github.trysac.sre_runbooks_slo

import java.nio.file.Files
import java.nio.file.Path

/**
 * Evaluates rules `SK049-R01` through `SK049-R08` against an [SloSpec] and its runbooks.
 */
public object SloValidator {
    private val SUPPORTED_WINDOWS: Set<String> = setOf("7d", "14d", "28d", "30d", "90d")

    private val LONG_WINDOW_REGEX: Regex = Regex("^\\(?\\s*slo:sli_error:ratio_rate(\\w+)")
    private val PAGE_LONG_WINDOWS: Set<String> = setOf("1h", "6h")

    private val REQUIRED_SECTIONS: List<Pair<String, Regex>> =
        listOf(
            "symptom" to Regex("(?im)^#+\\s*(symptom|symptoms|sintoma|s\u00edntoma)\\b"),
            "impact" to Regex("(?im)^#+\\s*(impact|impacto)\\b"),
            "diagnosis" to Regex("(?im)^#+\\s*(diagnosis|diagnostic|diagnostico|diagn\u00f3stico)\\b"),
            "mitigation" to Regex("(?im)^#+\\s*(mitigation|mitigacion|mitigaci\u00f3n)\\b"),
            "escalation" to Regex("(?im)^#+\\s*(escalation|escalamiento)\\b"),
            "verification" to Regex("(?im)^#+\\s*(verification|verificacion|verificaci\u00f3n)\\b"),
        )

    /**
     * Validates [spec] where relative runbook paths are resolved against [baseDir].
     *
     * @param spec Parsed SLO specification.
     * @param sourceFile Display path for the SLO file in findings.
     * @param baseDir Base directory used to resolve runbook files (optional).
     * @param runbookLookup In-memory lookup function for runbook file content by relative path.
     */
    public fun validate(
        spec: SloSpec,
        sourceFile: String = "slo.yaml",
        baseDir: Path? = null,
        runbookLookup: ((String) -> String?)? = null,
    ): ValidationReport {
        val findings = mutableListOf<Finding>()

        checkR01Objective(spec, sourceFile, findings)
        checkR02SliTotal(spec, sourceFile, findings)
        checkR03Window(spec, sourceFile, findings)
        checkR08Owner(spec, sourceFile, findings)

        val alertsToInspect = spec.alerts.ifEmpty { BurnRateGenerator.defaultAlertsFor(spec) }
        for (alert in alertsToInspect) {
            checkR05StaticThreshold(alert, sourceFile, findings)
            checkR06PageSeverity(alert, sourceFile, findings)
            checkR04AndR07Runbook(alert, sourceFile, baseDir, runbookLookup, findings)
        }

        val sorted =
            findings.sortedWith(
                compareBy<Finding> { it.file }
                    .thenBy { it.line }
                    .thenBy { it.ruleId }
                    .thenBy { it.message },
            )
        return ValidationReport(
            service = spec.service,
            valid = sorted.isEmpty(),
            findings = sorted,
        )
    }

    private fun checkR01Objective(
        spec: SloSpec,
        sourceFile: String,
        findings: MutableList<Finding>,
    ) {
        val obj = spec.objective
        val line = spec.lines["objective"] ?: 1
        if (obj <= 0.0 || obj >= 1.0) {
            findings.add(
                Finding(
                    ruleId = "SK049-R01",
                    severity = "error",
                    file = sourceFile,
                    line = line,
                    message = "SLO objective $obj is outside the open interval (0, 1); specify a ratio such as 0.999.",
                ),
            )
        }
    }

    private fun checkR02SliTotal(
        spec: SloSpec,
        sourceFile: String,
        findings: MutableList<Finding>,
    ) {
        val line = spec.sli.totalLine
        if (spec.sli.good.isBlank() || spec.sli.total.isBlank()) {
            findings.add(
                Finding(
                    ruleId = "SK049-R02",
                    severity = "error",
                    file = sourceFile,
                    line = line,
                    message = "SLI definition must include non-empty 'good' and 'total' PromQL queries.",
                ),
            )
        }
    }

    private fun checkR03Window(
        spec: SloSpec,
        sourceFile: String,
        findings: MutableList<Finding>,
    ) {
        val line = spec.lines["window"] ?: 1
        if (spec.window !in SUPPORTED_WINDOWS) {
            findings.add(
                Finding(
                    ruleId = "SK049-R03",
                    severity = "error",
                    file = sourceFile,
                    line = line,
                    message = "Unsupported SLO window '${spec.window}'; supported windows are 7d, 14d, 28d, 30d, 90d.",
                ),
            )
        }
    }

    private fun checkR08Owner(
        spec: SloSpec,
        sourceFile: String,
        findings: MutableList<Finding>,
    ) {
        val line = spec.lines["owner"] ?: 1
        val normalized = spec.owner.trim().lowercase()
        val isInvalidOwner =
            normalized.isEmpty() ||
                normalized == "tbd" ||
                normalized == "todo" ||
                normalized == "unassigned" ||
                normalized == "none"
        if (isInvalidOwner) {
            findings.add(
                Finding(
                    ruleId = "SK049-R08",
                    severity = "error",
                    file = sourceFile,
                    line = line,
                    message = "SLO is missing a valid responsible owner (found '${spec.owner}').",
                ),
            )
        }
    }

    private fun checkR05StaticThreshold(
        alert: AlertSpec,
        sourceFile: String,
        findings: MutableList<Finding>,
    ) {
        val expr = alert.expr.trim()
        if (expr.isEmpty()) return
        val hasMultiWindow =
            expr.contains(" and ", ignoreCase = true) &&
                (expr.contains("ratio_rate") || expr.contains("burn"))
        if (!hasMultiWindow) {
            findings.add(
                Finding(
                    ruleId = "SK049-R05",
                    severity = "error",
                    file = sourceFile,
                    line = alert.line,
                    message =
                        buildString {
                            append("Alert '").append(alert.alert)
                            append("' uses a static threshold instead of a multi-window burn-rate expression.")
                        },
                ),
            )
        }
    }

    private fun checkR06PageSeverity(
        alert: AlertSpec,
        sourceFile: String,
        findings: MutableList<Finding>,
    ) {
        val isFastOrSlowPage =
            alert.alert.contains("Fast", ignoreCase = true) ||
                alert.alert.contains("Slow", ignoreCase = true) ||
                alert.alert.contains("Page", ignoreCase = true) ||
                alert.expr.contains("14.4") ||
                LONG_WINDOW_REGEX.find(alert.expr)?.groupValues?.get(1) in PAGE_LONG_WINDOWS
        if (isFastOrSlowPage && alert.severity.lowercase() !in setOf("critical", "page")) {
            findings.add(
                Finding(
                    ruleId = "SK049-R06",
                    severity = "error",
                    file = sourceFile,
                    line = alert.line,
                    message =
                        buildString {
                            append("Page-level burn-rate alert '").append(alert.alert)
                            append("' has severity '").append(alert.severity).append("' (want 'critical').")
                        },
                ),
            )
        }
    }

    private fun checkR04AndR07Runbook(
        alert: AlertSpec,
        sourceFile: String,
        baseDir: Path?,
        runbookLookup: ((String) -> String?)?,
        findings: MutableList<Finding>,
    ) {
        val rbPath = alert.runbook.trim()
        if (rbPath.isEmpty()) {
            findings.add(
                Finding(
                    ruleId = "SK049-R04",
                    severity = "error",
                    file = sourceFile,
                    line = alert.line,
                    message = "Alert '${alert.alert}' does not link to a runbook.",
                ),
            )
            return
        }
        val content: String? =
            when {
                runbookLookup != null -> {
                    runbookLookup(rbPath)
                }

                baseDir != null -> {
                    val resolved = baseDir.resolve(rbPath).normalize()
                    if (Files.isRegularFile(resolved)) Files.readString(resolved) else null
                }

                else -> {
                    null
                }
            }
        if (runbookLookup != null || baseDir != null) {
            if (content == null) {
                findings.add(
                    Finding(
                        ruleId = "SK049-R04",
                        severity = "error",
                        file = sourceFile,
                        line = alert.line,
                        message = "Runbook '$rbPath' linked by alert '${alert.alert}' does not exist.",
                    ),
                )
            } else {
                val missing =
                    REQUIRED_SECTIONS
                        .filter { (_, regex) -> !regex.containsMatchIn(content) }
                        .map { it.first }
                if (missing.isNotEmpty()) {
                    findings.add(
                        Finding(
                            ruleId = "SK049-R07",
                            severity = "error",
                            file = rbPath,
                            line = 1,
                            message = "Runbook '$rbPath' is missing mandatory sections: ${missing.joinToString(", ")}.",
                        ),
                    )
                }
            }
        }
    }
}
