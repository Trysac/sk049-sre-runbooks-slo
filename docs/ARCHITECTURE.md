# Architecture

## Purpose

`io.github.trysac:sre-runbooks-slo` is a small, dependency-free Kotlin library: Write incident runbooks and define SLOs; generate Prometheus multi-window burn-rate alert and recording rules from a YAML SLO, with runbook links and validation. File-only, no metrics access

## Shape

```text
caller code --> package io.github.trysac.sre_runbooks_slo (src/main/kotlin)
                    |
                    +-- objects and top-level functions that are pure; no I/O, no global mutable state
                    +-- internal or private helpers (optional)
```

- **Public API**: every public declaration of the package. `internal` and `private` declarations
  may change without a major version.
- **Errors**: invalid input throws an `IllegalArgumentException` subclass of the library (such as
  `BlankInputException`) documented with `@throws`. The library never prints or exits.
- **Side effects**: none. If a feature needs I/O, accept an `InputStream`, a `Reader` or a small
  interface instead of opening resources, and record the choice in an ADR.

## Quality contract

`scripts/Check.java` is the single definition of the gates; `fabrica.json` tells the factory and CI
how to run it. See [TESTING.md](TESTING.md).

## Decisions

Architecture decisions are recorded in [decisions/](decisions/) as numbered ADRs.
