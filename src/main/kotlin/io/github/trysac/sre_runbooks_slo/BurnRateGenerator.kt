package io.github.trysac.sre_runbooks_slo

import java.util.Locale

/**
 * Generates multi-window, multi-burn-rate Prometheus recording and alerting rules
 * and structured incident runbooks.
 */
public object BurnRateGenerator {
    /**
     * Standard Google SRE Workbook multi-window burn-rate tiers:
     * - 1h / 5m at factor 14.4 (`critical` page)
     * - 6h / 30m at factor 6.0 (`critical` page)
     * - 3d / 6h at factor 1.0 (`warning` ticket)
     */
    public val STANDARD_TIERS: List<BurnRateTier> =
        listOf(
            BurnRateTier(
                id = "page-fast",
                alertSuffix = "HighErrorBurnRateFast",
                longWindow = "1h",
                shortWindow = "5m",
                factor = 14.4,
                severity = "critical",
            ),
            BurnRateTier(
                id = "page-slow",
                alertSuffix = "HighErrorBurnRateSlow",
                longWindow = "6h",
                shortWindow = "30m",
                factor = 6.0,
                severity = "critical",
            ),
            BurnRateTier(
                id = "ticket",
                alertSuffix = "ErrorBudgetBurnTicket",
                longWindow = "3d",
                shortWindow = "6h",
                factor = 1.0,
                severity = "warning",
            ),
        )

    private val RECORDING_WINDOWS: List<String> = listOf("5m", "30m", "1h", "6h", "3d")

    /**
     * Computes the error-rate threshold for a given [objective] (in (0,1)) and [burnFactor].
     * Formula: `(1 - objective) * burnFactor`.
     */
    public fun thresholdFor(
        objective: Double,
        burnFactor: Double,
    ): Double {
        if (objective <= 0.0 || objective >= 1.0) {
            throw SloException("INVALID_OBJECTIVE", "Objective must be in (0, 1), got $objective")
        }
        if (burnFactor <= 0.0) {
            throw SloException("INVALID_FACTOR", "Burn factor must be positive, got $burnFactor")
        }
        val errorBudget = 1.0 - objective
        return errorBudget * burnFactor
    }

    /**
     * Formats a numeric threshold deterministically without trailing zeros.
     */
    public fun formatNumber(value: Double): String {
        val formatted = String.format(Locale.US, "%.8f", value)
        return formatted.trimEnd('0').trimEnd('.')
    }

    /**
     * Converts a kebab/snake service name into PascalCase for Prometheus alert identifiers.
     */
    public fun toPascalCase(service: String): String =
        service
            .split(Regex("[^a-zA-Z0-9]+"))
            .filter { it.isNotEmpty() }
            .joinToString("") { part ->
                part.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
            }

    /**
     * Computes the default alert names for a service.
     */
    public fun defaultAlertsFor(spec: SloSpec): List<AlertSpec> {
        val prefix = toPascalCase(spec.service)
        val budget = 1.0 - spec.normalizedObjective
        return STANDARD_TIERS.map { tier ->
            val alertName = "$prefix${tier.alertSuffix}"
            val threshold = formatNumber(budget * tier.factor)
            val longRec = "slo:sli_error:ratio_rate${tier.longWindow}"
            val shortRec = "slo:sli_error:ratio_rate${tier.shortWindow}"
            val expr =
                buildString {
                    append(longRec)
                    append("{service=\"")
                    append(spec.service)
                    append("\"} > (")
                    append(formatNumber(tier.factor))
                    append(" * ")
                    append(formatNumber(budget))
                    append(") and ")
                    append(shortRec)
                    append("{service=\"")
                    append(spec.service)
                    append("\"} > (")
                    append(formatNumber(tier.factor))
                    append(" * ")
                    append(formatNumber(budget))
                    append(") # threshold=")
                    append(threshold)
                }
            AlertSpec(
                alert = alertName,
                expr = expr,
                severity = tier.severity,
                runbook = "${spec.runbookDir.trimEnd('/')}/$alertName.md",
                line = spec.lines["service"] ?: 1,
            )
        }
    }

    /**
     * Generates a Prometheus `rules.yaml` file with recording rules and multi-window burn-rate alerts.
     */
    public fun generatePrometheusRules(spec: SloSpec): String {
        val budgetStr = formatNumber(1.0 - spec.normalizedObjective)
        val sb = StringBuilder()
        sb.append("groups:\n")
        sb.append("  - name: ").append(spec.service).append("-slo-recording\n")
        sb.append("    rules:\n")
        for (win in RECORDING_WINDOWS) {
            val goodExpr =
                spec.sli.good
                    .replace("\$window", win)
                    .replace("[5m]", "[$win]")
            val totalExpr =
                spec.sli.total
                    .replace("\$window", win)
                    .replace("[5m]", "[$win]")
            sb.append("      - record: slo:sli_error:ratio_rate").append(win).append("\n")
            sb
                .append("        expr: 1 - (")
                .append(goodExpr)
                .append(") / (")
                .append(totalExpr)
                .append(")\n")
            sb.append("        labels:\n")
            sb.append("          service: ").append(spec.service).append("\n")
            sb.append("          window: ").append(win).append("\n")
        }
        sb.append("  - name: ").append(spec.service).append("-slo-alerts\n")
        sb.append("    rules:\n")
        val prefix = toPascalCase(spec.service)
        for (tier in STANDARD_TIERS) {
            val alertName = "$prefix${tier.alertSuffix}"
            val factorStr = formatNumber(tier.factor)
            val thresholdStr = formatNumber((1.0 - spec.normalizedObjective) * tier.factor)
            val runbookPath = "${spec.runbookDir.trimEnd('/')}/$alertName.md"
            sb.append("      - alert: ").append(alertName).append("\n")
            sb.append("        expr: >\n")
            sb
                .append("          (")
                .append("slo:sli_error:ratio_rate")
                .append(tier.longWindow)
                .append("{service=\"")
                .append(spec.service)
                .append("\"} > (")
                .append(factorStr)
                .append(" * ")
                .append(budgetStr)
                .append(")")
                .append(" and ")
                .append("slo:sli_error:ratio_rate")
                .append(tier.shortWindow)
                .append("{service=\"")
                .append(spec.service)
                .append("\"} > (")
                .append(factorStr)
                .append(" * ")
                .append(budgetStr)
                .append(")")
                .append(")\n")
            sb.append("        for: 2m\n")
            sb.append("        labels:\n")
            sb.append("          service: ").append(spec.service).append("\n")
            sb.append("          severity: ").append(tier.severity).append("\n")
            sb.append("          burn_factor: \"").append(factorStr).append("\"\n")
            sb.append("          threshold: \"").append(thresholdStr).append("\"\n")
            sb.append("          owner: ").append(spec.owner).append("\n")
            sb.append("        annotations:\n")
            sb
                .append("          summary: \"")
                .append(spec.service)
                .append(" burn rate ")
                .append(factorStr)
                .append("x over ")
                .append(tier.longWindow)
                .append("/")
                .append(tier.shortWindow)
                .append("\"\n")
            sb.append("          runbook_url: \"").append(runbookPath).append("\"\n")
        }
        return sb.toString()
    }

    /**
     * Generates a complete incident runbook in Markdown containing all six mandatory sections.
     */
    public fun generateRunbook(
        spec: SloSpec,
        alertId: String,
    ): String {
        val sb = StringBuilder()
        sb.append("# Runbook: ").append(alertId).append("\n\n")
        sb.append("- **Service**: `").append(spec.service).append("`\n")
        sb.append("- **Owner**: `").append(spec.owner).append("`\n")
        sb
            .append("- **SLO Objective**: `")
            .append(formatNumber(spec.normalizedObjective))
            .append("` over `")
            .append(spec.window)
            .append("`\n\n")
        sb.append("## Symptom\n\n")
        sb
            .append("The multi-window error budget burn-rate alert `")
            .append(alertId)
            .append("` is firing for service `")
            .append(spec.service)
            .append("`.\n\n")
        sb.append("## Impact\n\n")
        sb
            .append("Users of `")
            .append(spec.service)
            .append("` are experiencing elevated errors or latency degradation that threatens the ")
            .append(spec.window)
            .append(" error budget.\n\n")
        sb.append("## Diagnosis\n\n")
        sb.append("1. Inspect recent deployments and configuration changes for `").append(spec.service).append("`.\n")
        sb.append("2. Check the SLI queries:\n")
        sb.append("   - Good: `").append(spec.sli.good).append("`\n")
        sb.append("   - Total: `").append(spec.sli.total).append("`\n")
        sb.append("3. Verify upstream dependencies and resource saturation.\n\n")
        sb.append("## Mitigation\n\n")
        sb
            .append("1. If correlated with a recent rollout, roll back `")
            .append(spec.service)
            .append("` to the previous known-good version.\n")
        sb.append("2. If caused by dependency failure, enable circuit breakers or degraded fallback mode.\n")
        sb.append("3. If caused by traffic spike or saturation, scale out replicas and apply rate limiting.\n\n")
        sb.append("## Escalation\n\n")
        sb.append("1. Page the primary on-call for `").append(spec.owner).append("`.\n")
        sb.append("2. If unmitigated after 15 minutes, escalate to incident commander and adjacent owners.\n\n")
        sb.append("## Verification\n\n")
        sb.append("1. Confirm the short-window (5m / 30m) burn rate drops below `1.0`.\n")
        sb
            .append("2. Confirm `")
            .append(alertId)
            .append("` resolves cleanly and record timeline notes for the blameless postmortem.\n")
        return sb.toString()
    }

    /**
     * Generates a starter `slo.yaml` file for `sloctl init`.
     */
    public fun generateInitSlo(
        service: String,
        kind: SliKind,
    ): String {
        val cleanService = service.trim()
        if (cleanService.isEmpty()) {
            throw UsageException("EMPTY_SERVICE", "Service name must not be blank")
        }
        val (good, total) =
            when (kind) {
                SliKind.AVAILABILITY -> {
                    "sum(rate(http_requests_total{service=\"$cleanService\",status!~\"5..\"}[5m]))" to
                        "sum(rate(http_requests_total{service=\"$cleanService\"}[5m]))"
                }

                SliKind.LATENCY -> {
                    "sum(rate(http_request_duration_seconds_bucket{service=\"$cleanService\",le=\"0.25\"}[5m]))" to
                        "sum(rate(http_request_duration_seconds_count{service=\"$cleanService\"}[5m]))"
                }
            }
        return buildString {
            append("service: ").append(cleanService).append("\n")
            append("owner: sre-team\n")
            append("objective: 0.999\n")
            append("window: 30d\n")
            append("runbook_dir: runbooks\n")
            append("sli:\n")
            append("  good: '").append(good).append("'\n")
            append("  total: '").append(total).append("'\n")
        }
    }
}
