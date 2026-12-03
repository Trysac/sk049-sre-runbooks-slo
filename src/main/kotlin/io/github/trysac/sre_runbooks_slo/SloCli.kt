package io.github.trysac.sre_runbooks_slo

import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * Result of executing a `sloctl` CLI command.
 *
 * @property exitCode Process exit code (`0` ok, `1` findings, `2` usage error).
 * @property stdout Captured standard output.
 * @property stderr Captured standard error.
 */
public data class CliResult(
    public val exitCode: Int,
    public val stdout: String,
    public val stderr: String = "",
)

/**
 * Deterministic command-line interface (`sloctl`) for `sre-runbooks-slo`.
 */
public object SloCli {
    /**
     * Prints the CLI usage instructions.
     */
    public fun printUsage(): String = usageText()

    /**
     * Runs `sloctl` with [args] resolved relative to [workingDir] without exiting the JVM.
     */
    public fun run(
        args: List<String>,
        workingDir: Path = Path.of("."),
    ): CliResult =
        try {
            if (args.isEmpty() || args.first() in setOf("-h", "--help", "help")) {
                CliResult(0, usageText())
            } else {
                when (val sub = args.first()) {
                    "init" -> runInit(args.drop(1), workingDir)
                    "validate" -> runValidate(args.drop(1), workingDir)
                    "rules" -> runRules(args.drop(1), workingDir)
                    "runbook" -> runRunbook(args.drop(1), workingDir)
                    else -> CliResult(2, "", "Unknown command: $sub\n${usageText()}")
                }
            }
        } catch (e: SloException) {
            CliResult(2, "", "Error [${e.code}]: ${e.message}\n")
        }

    private fun runInit(
        args: List<String>,
        workingDir: Path,
    ): CliResult {
        var service: String? = null
        var sli = SliKind.AVAILABILITY
        var outPath: String? = null
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--service" -> {
                    service = args.getOrNull(++i)
                        ?: throw UsageException("MISSING_ARG", "--service requires a value")
                }

                "--sli" -> {
                    val raw =
                        args.getOrNull(++i)
                            ?: throw UsageException("MISSING_ARG", "--sli requires a value")
                    sli = SliKind.fromId(raw)
                }

                "--out" -> {
                    outPath = args.getOrNull(++i)
                        ?: throw UsageException("MISSING_ARG", "--out requires a value")
                }

                else -> {
                    throw UsageException("UNKNOWN_FLAG", "Unknown flag for init: $arg")
                }
            }
            i++
        }
        val svc = service ?: throw UsageException("MISSING_SERVICE", "--service <name> is required")
        val yaml = BurnRateGenerator.generateInitSlo(svc, sli)
        if (outPath != null) {
            val target = workingDir.resolve(outPath)
            target.parent?.let { Files.createDirectories(it) }
            Files.writeString(target, yaml)
        }
        return CliResult(0, yaml)
    }

    private fun runValidate(
        args: List<String>,
        workingDir: Path,
    ): CliResult {
        var fileArg: String? = null
        var format = OutputFormat.JSON
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--format" -> {
                    val raw =
                        args.getOrNull(++i)
                            ?: throw UsageException("MISSING_ARG", "--format requires json or md")
                    format = OutputFormat.fromId(raw)
                }

                else -> {
                    if (arg.startsWith("-")) {
                        throw UsageException("UNKNOWN_FLAG", "Unknown flag for validate: $arg")
                    }
                    if (fileArg != null) {
                        throw UsageException("EXTRA_ARG", "Unexpected extra argument: $arg")
                    }
                    fileArg = arg
                }
            }
            i++
        }
        val targetArg = fileArg ?: throw UsageException("MISSING_FILE", "validate requires <slo.yaml>")
        val resolved = workingDir.resolve(targetArg)
        if (!Files.isRegularFile(resolved)) {
            throw UsageException("FILE_NOT_FOUND", "File not found: $targetArg")
        }
        val content = Files.readString(resolved)
        val spec = YamlParser.parseSlo(content)
        val report =
            SloValidator.validate(
                spec = spec,
                sourceFile = targetArg,
                baseDir = resolved.parent ?: workingDir,
            )
        val rendered = ReportFormatter.format(report, format)
        val exitCode = if (report.valid) 0 else 1
        return CliResult(exitCode, rendered)
    }

    private fun runRules(
        args: List<String>,
        workingDir: Path,
    ): CliResult {
        var fileArg: String? = null
        var outArg: String? = null
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--out" -> {
                    outArg = args.getOrNull(++i)
                        ?: throw UsageException("MISSING_ARG", "--out requires a file path")
                }

                else -> {
                    if (arg.startsWith("-")) {
                        throw UsageException("UNKNOWN_FLAG", "Unknown flag for rules: $arg")
                    }
                    fileArg = arg
                }
            }
            i++
        }
        val targetArg = fileArg ?: throw UsageException("MISSING_FILE", "rules requires <slo.yaml>")
        val resolved = workingDir.resolve(targetArg)
        if (!Files.isRegularFile(resolved)) {
            throw UsageException("FILE_NOT_FOUND", "File not found: $targetArg")
        }
        val spec = YamlParser.parseSlo(Files.readString(resolved))
        if (spec.objective <= 0.0 || spec.objective >= 1.0) {
            throw UsageException("INVALID_OBJECTIVE", "Objective must be in (0, 1) to generate rules")
        }
        val rulesYaml = BurnRateGenerator.generatePrometheusRules(spec)
        if (outArg != null) {
            val outFile = workingDir.resolve(outArg)
            outFile.parent?.let { Files.createDirectories(it) }
            Files.writeString(outFile, rulesYaml)
        }
        return CliResult(0, rulesYaml)
    }

    private fun runRunbook(
        args: List<String>,
        workingDir: Path,
    ): CliResult {
        var fileArg: String? = null
        var alertId: String? = null
        var outDirArg: String? = null
        var i = 0
        while (i < args.size) {
            when (val arg = args[i]) {
                "--alert" -> {
                    alertId = args.getOrNull(++i)
                        ?: throw UsageException("MISSING_ARG", "--alert requires an alert id")
                }

                "--out" -> {
                    outDirArg = args.getOrNull(++i)
                        ?: throw UsageException("MISSING_ARG", "--out requires a directory path")
                }

                else -> {
                    if (arg.startsWith("-")) {
                        throw UsageException("UNKNOWN_FLAG", "Unknown flag for runbook: $arg")
                    }
                    fileArg = arg
                }
            }
            i++
        }
        val targetArg = fileArg ?: throw UsageException("MISSING_FILE", "runbook requires <slo.yaml>")
        val targetAlert = alertId ?: throw UsageException("MISSING_ALERT", "--alert <id> is required")
        val resolved = workingDir.resolve(targetArg)
        if (!Files.isRegularFile(resolved)) {
            throw UsageException("FILE_NOT_FOUND", "File not found: $targetArg")
        }
        val spec = YamlParser.parseSlo(Files.readString(resolved))
        val markdown = BurnRateGenerator.generateRunbook(spec, targetAlert)
        if (outDirArg != null) {
            val dir = workingDir.resolve(outDirArg)
            Files.createDirectories(dir)
            Files.writeString(dir.resolve("$targetAlert.md"), markdown)
        }
        return CliResult(0, markdown)
    }

    private fun usageText(): String =
        """
        sloctl - SRE Runbooks and Multi-Window Burn-Rate SLO CLI
        Usage:
          sloctl init --service <name> --sli availability|latency [--out slo.yaml]
          sloctl validate <slo.yaml> [--format json|md]
          sloctl rules <slo.yaml> [--out rules.yaml]
          sloctl runbook <slo.yaml> --alert <id> [--out runbooks/]
        """.trimIndent() + "\n"
}

/**
 * Main entry point for the CLI.
 */
public fun main(args: Array<String>) {
    val res = SloCli.run(args.toList())
    if (res.stdout.isNotEmpty()) print(res.stdout)
    if (res.stderr.isNotEmpty()) System.err.print(res.stderr)
    exitProcess(res.exitCode)
}
