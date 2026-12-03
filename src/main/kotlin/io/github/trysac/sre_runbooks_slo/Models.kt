package io.github.trysac.sre_runbooks_slo

/**
 * Supported SLI kinds for initialization and validation.
 *
 * @property id Short identifier for CLI and configuration.
 */
public enum class SliKind(
    public val id: String,
) {
    /** Availability SLI based on good and total requests. */
    AVAILABILITY("availability"),

    /** Latency SLI based on duration histogram buckets and counts. */
    LATENCY("latency"),
    ;

    /** Factory and parsing helpers for [SliKind]. */
    public companion object {
        /**
         * Parses a [SliKind] from its lowercase string identifier.
         */
        public fun fromId(value: String): SliKind =
            entries.firstOrNull { it.id == value.trim().lowercase() }
                ?: throw UsageException("INVALID_SLI_KIND", "Unsupported SLI kind: $value")
    }
}

/**
 * Output format for validation reports.
 *
 * @property id Format identifier string.
 */
public enum class OutputFormat(
    public val id: String,
) {
    /** JSON output format. */
    JSON("json"),

    /** Markdown output format. */
    MD("md"),
    ;

    /** Factory and parsing helpers for [OutputFormat]. */
    public companion object {
        /**
         * Parses an [OutputFormat] from `json` or `md`.
         */
        public fun fromId(value: String): OutputFormat =
            entries.firstOrNull { it.id == value.trim().lowercase() }
                ?: throw UsageException("INVALID_FORMAT", "Unsupported format: $value (expected json or md)")
    }
}

/**
 * SLI queries defining good events and total events.
 *
 * @property good PromQL expression for good events.
 * @property total PromQL expression for total valid events.
 * @property goodLine 1-based line number of `good` in the source file.
 * @property totalLine 1-based line number of `total` in the source file.
 */
public data class SliQueries(
    public val good: String,
    public val total: String,
    public val goodLine: Int = 1,
    public val totalLine: Int = 1,
)

/**
 * Optional alert rule override or inspected Prometheus alert entry.
 *
 * @property alert Alert name.
 * @property expr PromQL expression.
 * @property severity Alert severity label.
 * @property runbook Path or URL to the incident runbook.
 * @property line 1-based line number in the source file.
 */
public data class AlertSpec(
    public val alert: String,
    public val expr: String = "",
    public val severity: String = "",
    public val runbook: String = "",
    public val line: Int = 1,
)

/**
 * Parsed SLO specification from `slo.yaml`.
 *
 * @property service Service identifier.
 * @property objective Target reliability objective in (0, 1) or percentage (0, 100).
 * @property window Rolling compliance window (e.g., `28d`, `30d`).
 * @property owner Owning team or handle.
 * @property sli SLI query pair.
 * @property runbookDir Relative directory for runbooks.
 * @property alerts Optional explicit alert declarations.
 * @property lines Map of field names to 1-based line numbers.
 */
public data class SloSpec(
    public val service: String,
    public val objective: Double,
    public val window: String,
    public val owner: String,
    public val sli: SliQueries,
    public val runbookDir: String = "runbooks",
    public val alerts: List<AlertSpec> = emptyList(),
    public val lines: Map<String, Int> = emptyMap(),
) {
    /**
     * Normalized objective in the open interval (0, 1) when specified as either ratio or percentage.
     */
    public val normalizedObjective: Double
        get() = if (objective > 1.0 && objective < 100.0) objective / 100.0 else objective

    /**
     * Error budget ratio `1 - objective`.
     */
    public val errorBudget: Double
        get() = 1.0 - normalizedObjective

    /**
     * Map of field names to 1-based source line numbers.
     */
    public fun getLines(): Map<String, Int> = lines
}

/**
 * Multi-window burn-rate tier definition.
 *
 * @property id Short tier identifier (`page-fast`, `page-slow`, `ticket`).
 * @property alertSuffix Suffix appended to the PascalCase service name.
 * @property longWindow Long observation window.
 * @property shortWindow Short confirmation window.
 * @property factor Burn-rate multiplier against the error budget.
 * @property severity Alert severity (`critical`, `warning`, `info`).
 */
public data class BurnRateTier(
    public val id: String,
    public val alertSuffix: String,
    public val longWindow: String,
    public val shortWindow: String,
    public val factor: Double,
    public val severity: String,
)

/**
 * A single validation finding emitted by a rule.
 *
 * @property ruleId Rule identifier (`SK049-R01` .. `SK049-R08`).
 * @property severity Severity (`error` or `warning`).
 * @property file Relative or provided path of the file with the finding.
 * @property line 1-based line number.
 * @property message Human-readable actionable message.
 */
public data class Finding(
    public val ruleId: String,
    public val severity: String,
    public val file: String,
    public val line: Int,
    public val message: String,
)

/**
 * Result of validating an SLO specification and its associated artifacts.
 *
 * @property service Service name.
 * @property valid True when there are no findings.
 * @property findings Deterministically sorted list of findings.
 */
public data class ValidationReport(
    public val service: String,
    public val valid: Boolean,
    public val findings: List<Finding>,
)
