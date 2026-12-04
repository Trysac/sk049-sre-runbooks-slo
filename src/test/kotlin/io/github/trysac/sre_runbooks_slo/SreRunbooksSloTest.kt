package io.github.trysac.sre_runbooks_slo

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Unit and end-to-end tests covering all 8 rules (`SK049-R01` .. `SK049-R08`),
 * CLI commands, golden Prometheus rules, and deterministic output.
 */
class SreRunbooksSloTest {
    private val fixturesRoot: Path = Path.of("src/test/resources/fixtures")

    @Test
    fun `case 1 and 6 - 99_9 percent SLO at 30d generates golden rules with factors 14_4 and 6`() {
        val sloFile = fixturesRoot.resolve("valid_999/slo.yaml")
        val goldenFile = fixturesRoot.resolve("valid_999/expected-rules.golden")
        val spec = YamlParser.parseSlo(Files.readString(sloFile))

        assertEquals(0.999, spec.normalizedObjective, 1e-9)
        assertEquals(0.001, spec.errorBudget, 1e-9)
        assertEquals(0.0144, BurnRateGenerator.thresholdFor(spec.normalizedObjective, 14.4), 1e-9)
        assertEquals(0.006, BurnRateGenerator.thresholdFor(spec.normalizedObjective, 6.0), 1e-9)

        val generated = BurnRateGenerator.generatePrometheusRules(spec)
        val expected = Files.readString(goldenFile)
        assertEquals(expected, generated)

        val report =
            SloValidator.validate(
                spec = spec,
                sourceFile = "slo.yaml",
                baseDir = fixturesRoot.resolve("valid_999"),
            )
        assertTrue(report.valid, "Expected valid report but got: ${report.findings}")
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun `case 2 - objective 1_2 triggers SK049-R01 and valid objective passes`() {
        val badYaml = Files.readString(fixturesRoot.resolve("invalid_cases/r01_objective_1_2.yaml"))
        val badSpec = YamlParser.parseSlo(badYaml)
        val badReport = SloValidator.validate(badSpec, "r01.yaml")
        assertFalse(badReport.valid)
        assertTrue(badReport.findings.any { it.ruleId == "SK049-R01" })

        val goodSpec = badSpec.copy(objective = 0.999)
        val goodReport = SloValidator.validate(goodSpec, "r01-ok.yaml")
        assertFalse(goodReport.findings.any { it.ruleId == "SK049-R01" })
    }

    @Test
    fun `case 3 - missing total triggers SK049-R02 and complete SLI passes`() {
        val badYaml = Files.readString(fixturesRoot.resolve("invalid_cases/r02_missing_total.yaml"))
        val badSpec = YamlParser.parseSlo(badYaml)
        val badReport = SloValidator.validate(badSpec, "r02.yaml")
        assertFalse(badReport.valid)
        assertTrue(badReport.findings.any { it.ruleId == "SK049-R02" })

        val goodSpec =
            badSpec.copy(
                sli = badSpec.sli.copy(total = "sum(rate(http_requests_total{service=\"checkout\"}[5m]))"),
            )
        val goodReport = SloValidator.validate(goodSpec, "r02-ok.yaml")
        assertFalse(goodReport.findings.any { it.ruleId == "SK049-R02" })
    }

    @Test
    fun `unsupported window triggers SK049-R03 and supported 30d window passes`() {
        val badYaml = Files.readString(fixturesRoot.resolve("invalid_cases/r03_bad_window.yaml"))
        val badSpec = YamlParser.parseSlo(badYaml)
        val badReport = SloValidator.validate(badSpec, "r03.yaml")
        assertFalse(badReport.valid)
        assertTrue(badReport.findings.any { it.ruleId == "SK049-R03" })

        val goodSpec = badSpec.copy(window = "30d")
        val goodReport = SloValidator.validate(goodSpec, "r03-ok.yaml")
        assertFalse(goodReport.findings.any { it.ruleId == "SK049-R03" })
    }

    @Test
    fun `case 4 - missing runbook triggers SK049-R04 and existing runbook passes`(
        @TempDir tempDir: Path,
    ) {
        val sloFile = fixturesRoot.resolve("valid_999/slo.yaml")
        val targetSlo = tempDir.resolve("slo.yaml")
        Files.copy(sloFile, targetSlo)

        val failRes = SloCli.run(listOf("validate", "slo.yaml", "--format", "json"), tempDir)
        assertEquals(1, failRes.exitCode)
        assertTrue(failRes.stdout.contains("SK049-R04"))

        for (alert in listOf(
            "CheckoutHighErrorBurnRateFast",
            "CheckoutHighErrorBurnRateSlow",
            "CheckoutErrorBudgetBurnTicket",
        )) {
            val rbRes =
                SloCli.run(
                    listOf("runbook", "slo.yaml", "--alert", alert, "--out", "runbooks"),
                    tempDir,
                )
            assertEquals(0, rbRes.exitCode)
        }

        val passRes = SloCli.run(listOf("validate", "slo.yaml", "--format", "json"), tempDir)
        assertEquals(0, passRes.exitCode, "Expected 0 exit code, got output: ${passRes.stdout}")
        assertFalse(passRes.stdout.contains("SK049-R04"))
    }

    @Test
    fun `static threshold alert triggers SK049-R05 and multi-window alert passes`() {
        val badYaml = Files.readString(fixturesRoot.resolve("invalid_cases/r05_static_threshold.yaml"))
        val badSpec = YamlParser.parseSlo(badYaml)
        val badReport = SloValidator.validate(badSpec, "r05.yaml")
        assertTrue(badReport.findings.any { it.ruleId == "SK049-R05" })

        val goodSpec = badSpec.copy(alerts = BurnRateGenerator.defaultAlertsFor(badSpec))
        val goodReport = SloValidator.validate(goodSpec, "r05-ok.yaml")
        assertFalse(goodReport.findings.any { it.ruleId == "SK049-R05" })
    }

    @Test
    fun `wrong page severity triggers SK049-R06 and critical severity passes`() {
        val badYaml = Files.readString(fixturesRoot.resolve("invalid_cases/r06_wrong_severity.yaml"))
        val badSpec = YamlParser.parseSlo(badYaml)
        val badReport = SloValidator.validate(badSpec, "r06.yaml")
        assertTrue(badReport.findings.any { it.ruleId == "SK049-R06" })

        val fixedAlerts = badSpec.alerts.map { it.copy(severity = "critical") }
        val goodReport = SloValidator.validate(badSpec.copy(alerts = fixedAlerts), "r06-ok.yaml")
        assertFalse(goodReport.findings.any { it.ruleId == "SK049-R06" })
    }

    @Test
    fun `case 8 - runbook without escalation triggers SK049-R07 and full runbook passes`() {
        val validSlo = YamlParser.parseSlo(Files.readString(fixturesRoot.resolve("valid_999/slo.yaml")))
        val incompleteRunbook =
            Files.readString(
                fixturesRoot.resolve("invalid_cases/r07_runbook_no_escalation.md"),
            )
        val badReport =
            SloValidator.validate(
                spec = validSlo,
                sourceFile = "slo.yaml",
                runbookLookup = { incompleteRunbook },
            )
        assertFalse(badReport.valid)
        assertTrue(badReport.findings.any { it.ruleId == "SK049-R07" && it.message.contains("escalation") })

        val completeRunbook = BurnRateGenerator.generateRunbook(validSlo, "CheckoutHighErrorBurnRateFast")
        val goodReport =
            SloValidator.validate(
                spec = validSlo,
                sourceFile = "slo.yaml",
                runbookLookup = { completeRunbook },
            )
        assertTrue(goodReport.valid)
        assertFalse(goodReport.findings.any { it.ruleId == "SK049-R07" })
    }

    @Test
    fun `missing or placeholder owner triggers SK049-R08 and real owner passes`() {
        val badYaml = Files.readString(fixturesRoot.resolve("invalid_cases/r08_missing_owner.yaml"))
        val badSpec = YamlParser.parseSlo(badYaml)
        val badReport = SloValidator.validate(badSpec, "r08.yaml")
        assertTrue(badReport.findings.any { it.ruleId == "SK049-R08" })

        val goodReport = SloValidator.validate(badSpec.copy(owner = "payments-sre"), "r08-ok.yaml")
        assertFalse(goodReport.findings.any { it.ruleId == "SK049-R08" })
    }

    @Test
    fun `case 5 - latency SLO with histogram bucket and count generates valid rules`() {
        val latencyYaml = Files.readString(fixturesRoot.resolve("latency_histogram/slo.yaml"))
        val spec = YamlParser.parseSlo(latencyYaml)
        val rules = BurnRateGenerator.generatePrometheusRules(spec)
        assertTrue(rules.contains("http_request_duration_seconds_bucket"))
        assertTrue(rules.contains("http_request_duration_seconds_count"))
        assertTrue(rules.contains("SearchApiHighErrorBurnRateFast"))
    }

    @Test
    fun `case 7 - malformed YAML and invalid CLI flags return exit code 2`(
        @TempDir tempDir: Path,
    ) {
        val malformed = tempDir.resolve("bad.yaml")
        Files.writeString(malformed, "service: checkout\n\tinvalid_tab: true\n")
        val res = SloCli.run(listOf("validate", "bad.yaml"), tempDir)
        assertEquals(2, res.exitCode)

        val missingFile = SloCli.run(listOf("validate", "nonexistent.yaml"), tempDir)
        assertEquals(2, missingFile.exitCode)

        val badFormat = SloCli.run(listOf("validate", "bad.yaml", "--format", "xml"), tempDir)
        assertEquals(2, badFormat.exitCode)

        val unknownSub = SloCli.run(listOf("deploy"), tempDir)
        assertEquals(2, unknownSub.exitCode)
    }

    @Test
    fun `CLI init, rules, runbook and validate in json and md are byte-identical across 2 runs`(
        @TempDir tempDir: Path,
    ) {
        val init1 =
            SloCli.run(
                listOf("init", "--service", "billing-api", "--sli", "latency", "--out", "slo.yaml"),
                tempDir,
            )
        val init2 =
            SloCli.run(
                listOf("init", "--service", "billing-api", "--sli", "latency"),
                tempDir,
            )
        assertEquals(0, init1.exitCode)
        assertEquals(init1.stdout, init2.stdout)

        val rules1 = SloCli.run(listOf("rules", "slo.yaml", "--out", "rules.yaml"), tempDir)
        val rules2 = SloCli.run(listOf("rules", "slo.yaml"), tempDir)
        assertEquals(0, rules1.exitCode)
        assertEquals(rules1.stdout, rules2.stdout)

        val valMd1 = SloCli.run(listOf("validate", "slo.yaml", "--format", "md"), tempDir)
        val valMd2 = SloCli.run(listOf("validate", "slo.yaml", "--format", "md"), tempDir)
        assertEquals(1, valMd1.exitCode)
        assertEquals(valMd1.stdout, valMd2.stdout)
        assertTrue(valMd1.stdout.contains("SK049-R04"))

        val valJson1 = SloCli.run(listOf("validate", "slo.yaml", "--format", "json"), tempDir)
        val valJson2 = SloCli.run(listOf("validate", "slo.yaml", "--format", "json"), tempDir)
        assertEquals(1, valJson1.exitCode)
        assertEquals(valJson1.stdout, valJson2.stdout)
    }

    @Test
    fun `enforces input size limit and threshold guardrails`() {
        val huge = "service: a\n" + "#".repeat(YamlParser.MAX_INPUT_CHARS + 10)
        assertThrows<UsageException> { YamlParser.parseSlo(huge) }
        assertThrows<SloException> { BurnRateGenerator.thresholdFor(1.0, 14.4) }
        assertThrows<SloException> { BurnRateGenerator.thresholdFor(0.99, -1.0) }
    }
}
