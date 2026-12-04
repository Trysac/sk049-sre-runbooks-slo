# sre-runbooks-slo

Write incident runbooks and define SLOs; generate Prometheus multi-window burn-rate alert and recording rules from a YAML SLO, with runbook links and validation. File-only, no metrics access.

## Install

Build and test the Kotlin CLI and library with the Gradle wrapper:

```bash
./gradlew test
```

The Lite agent skill in `skill/sre-runbooks-slo/` requires only POSIX `sh` and `awk` and works without building the CLI.

## Usage

Validate an `slo.yaml` specification and generate multi-window burn-rate rules:

```kotlin
import io.github.trysac.sre_runbooks_slo.SloCli
import java.nio.file.Path

val init = SloCli.run(listOf("init", "--service", "checkout", "--sli", "availability"))
val rules = SloCli.run(listOf("rules", "slo.yaml"), Path.of("src/test/resources/fixtures/valid_999"))
val report = SloCli.run(listOf("validate", "slo.yaml", "--format", "json"), Path.of("src/test/resources/fixtures/valid_999"))
println(report.stdout)
```

Example output:

```json
{
  "service": "checkout",
  "valid": true,
  "findings": []
}
```

## Exit codes

| Code | Meaning |
| --- | --- |
| `0` | Validation passed with no findings, or generation succeeded. |
| `1` | One or more validation findings (`SK049-R01` .. `SK049-R08`) were detected. |
| `2` | Usage error, missing file, or malformed YAML input. |
