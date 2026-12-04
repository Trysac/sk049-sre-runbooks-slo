# Architecture

`sre-runbooks-slo` is structured as a zero-dependency Kotlin library and CLI (`sloctl`) paired with offline POSIX agent skills:

1. **`YamlParser`**: Deterministic parser for `slo.yaml` specifications with explicit input size (`262144` chars) and depth (`16`) limits.
2. **`BurnRateGenerator`**: Implements the Google SRE Workbook multi-window burn-rate equations (`(1 - objective) * factor`) across `1h/5m` (`14.4x`), `6h/30m` (`6x`), and `3d/6h` (`1x`), plus runbook scaffolding.
3. **`SloValidator`**: Evaluates rules `SK049-R01` through `SK049-R08` deterministically.
4. **`ReportFormatter` & `SloCli`**: Formats findings as JSON or Markdown and returns exit codes `0`, `1`, or `2`.
