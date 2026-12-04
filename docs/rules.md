# Validation Rules (`SK049-R01` .. `SK049-R08`)

## SK049-R01 — Objective outside `(0, 1)`

- **What**: Flags `objective` values that are `<= 0` or `>= 1` (for example `1.2` or `99.9`).
- **Why**: Error budget calculations `(1 - objective)` require a normalized probability ratio in the open interval `(0, 1)`.
- **Fix**: Express the target as a decimal ratio such as `0.999` for 99.9%.
- **Heuristic caveat**: Percentage numbers like `99.9` are flagged deliberately so all YAML files share a single unambiguous unit.

## SK049-R02 — SLI queries missing `total`

- **What**: Flags SLI definitions where `sli.good` or `sli.total` is missing or blank.
- **Why**: Error ratio recording rules divide good events by total valid events (`1 - good / total`).
- **Fix**: Provide both `sli.good` and `sli.total` PromQL expressions.
- **Heuristic caveat**: Checks presence and non-emptiness of the PromQL strings without connecting to a Prometheus server.

## SK049-R03 — Unsupported compliance window

- **What**: Flags `window` values outside the supported rolling windows (`7d`, `14d`, `28d`, `30d`, `90d`).
- **Why**: Standard multi-window burn-rate factors (`14.4`, `6`, `1`) are calibrated for standard rolling windows.
- **Fix**: Set `window: 28d` or `window: 30d`.
- **Heuristic caveat**: Custom calendar windows require custom factor tables and are rejected by default.

## SK049-R04 — Alert without runbook

- **What**: Flags any alert that lacks a runbook link or references a Markdown file that does not exist on disk.
- **Why**: Every paging or ticket alert must give the on-call engineer an immediate, actionable runbook.
- **Fix**: Generate the missing runbook with `sloctl runbook <slo.yaml> --alert <id> --out runbooks`.
- **Heuristic caveat**: Resolves relative file paths from the directory containing `slo.yaml`.

## SK049-R05 — Static threshold alert only

- **What**: Flags alerts whose expression uses a single static threshold instead of pairing a long and short burn-rate window (`and`).
- **Why**: Single-window static thresholds either page on brief spikes or reset too slowly after mitigation.
- **Fix**: Pair long and short burn-rate recording rules (`1h` with `5m`, `6h` with `30m`, `3d` with `6h`).
- **Heuristic caveat**: Inspects the PromQL expression structure for paired window conjunctions.

## SK049-R06 — Page burn-rate alert with wrong severity

- **What**: Flags fast (`1h/5m`, `14.4x`) or slow (`6h/30m`, `6x`) page-tier burn-rate alerts whose severity is not `critical` (or `page`).
- **Why**: High burn rates exhaust the monthly error budget in hours and require immediate paging.
- **Fix**: Set `severity: critical` on `1h/5m` and `6h/30m` burn-rate alerts.
- **Heuristic caveat**: Matches alert names and expressions referencing fast/slow page windows.

## SK049-R07 — Runbook missing mandatory sections

- **What**: Flags runbook Markdown files missing any of the six required sections: `Symptom`, `Impact`, `Diagnosis`, `Mitigation`, `Escalation`, `Verification`.
- **Why**: Incomplete runbooks stall incident mitigation and handoffs under pressure.
- **Fix**: Add level-2 headings (`## Symptom`, `## Impact`, `## Diagnosis`, `## Mitigation`, `## Escalation`, `## Verification`).
- **Heuristic caveat**: Matches English and Spanish section headings case-insensitively.

## SK049-R08 — Missing responsible owner

- **What**: Flags `slo.yaml` files with an empty `owner` or placeholder values (`TBD`, `TODO`, `unassigned`, `none`).
- **Why**: Unowned SLOs and alerts lead to unacknowledged pages and orphaned error budgets.
- **Fix**: Set `owner` to the owning team identifier (for example `payments-sre`).
- **Heuristic caveat**: Validates identifier presence without querying an external directory.
