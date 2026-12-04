# Zero-dependency YAML SLO parser, multi-window burn-rate generator, and runbook validator

Status: accepted (generated, pending human review)

## Context

Small SRE and backend teams need to replace noisy static threshold alerts with Google SRE multi-window burn-rate Prometheus rules and structured incident runbooks, validated offline with deterministic JSON and Markdown output and zero network or environment access.

## Decision

Implement a self-contained Kotlin parser, validator (`SK049-R01` through `SK049-R08`), Prometheus rule generator (`1h/5m` at 14.4x, `6h/30m` at 6x, `3d/6h` at 1x), and runbook generator under `io.github.trysac.sre_runbooks_slo`, paired with POSIX `awk`/`sh` scripts for the Lite and Pro skill packs.

## Consequences

The library and CLI require no external runtime dependencies, produce byte-identical output across runs, enforce explicit input size and depth limits, and allow the Lite skill to run via POSIX awk without compiling the CLI.
