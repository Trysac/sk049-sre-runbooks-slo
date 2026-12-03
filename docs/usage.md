# CLI Usage (`sloctl`)

`sloctl` is a deterministic, offline command-line interface for initializing YAML SLO specifications, validating SLOs and runbooks, and generating Prometheus multi-window burn-rate rules.

## Commands

### `sloctl init`

```text
sloctl init --service <name> --sli availability|latency [--out slo.yaml]
```

Scaffolds a starter `slo.yaml` file for an availability or latency (histogram bucket/count) SLI.

### `sloctl validate`

```text
sloctl validate <slo.yaml> [--format json|md]
```

Validates `<slo.yaml>` and any referenced runbook files against rules `SK049-R01` through `SK049-R08`.

- `--format json`: Emits a deterministic JSON object with `service`, `valid`, and `findings`.
- `--format md`: Emits a deterministic Markdown table of findings.

### `sloctl rules`

```text
sloctl rules <slo.yaml> [--out rules.yaml]
```

Generates Prometheus recording rules (`5m`, `30m`, `1h`, `6h`, `3d`) and multi-window burn-rate alert rules (`1h/5m` at `14.4x`, `6h/30m` at `6x`, and `3d/6h` at `1x`).

### `sloctl runbook`

```text
sloctl runbook <slo.yaml> --alert <id> [--out runbooks/]
```

Generates an incident runbook Markdown file containing all six required sections (`Symptom`, `Impact`, `Diagnosis`, `Mitigation`, `Escalation`, `Verification`).

## Exit codes

- `0`: No validation findings (or successful generation).
- `1`: One or more validation findings of severity `error`.
- `2`: Invalid CLI arguments, missing files, or malformed YAML.
