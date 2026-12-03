# Complete Rule Catalog (`SK049-R01` .. `SK049-R08`)

## SK049-R01 — Objective outside `(0, 1)`

Before:
```yaml
objective: 99.9
```
After:
```yaml
objective: 0.999
```

## SK049-R02 — SLI queries without `total`

Before:
```yaml
sli:
  good: 'sum(rate(http_requests_total{service="api",status!~"5.."}[5m]))'
```
After:
```yaml
sli:
  good: 'sum(rate(http_requests_total{service="api",status!~"5.."}[5m]))'
  total: 'sum(rate(http_requests_total{service="api"}[5m]))'
```

## SK049-R03 — Unsupported window

Before:
```yaml
window: 45d
```
After:
```yaml
window: 30d
```

## SK049-R04 — Alert without runbook

Every alert must specify a `runbook` / `runbook_url` path that exists on disk.

## SK049-R05 — Static threshold alert only

Alerts must combine a long window and a short window (`ratio_rate1h ... and ratio_rate5m ...`).

## SK049-R06 — Page burn-rate alert with wrong severity

Fast (`1h/5m`) and slow (`6h/30m`) burn-rate alerts must use `severity: critical`.

## SK049-R07 — Runbook missing mandatory sections

Runbooks must contain `## Symptom`, `## Impact`, `## Diagnosis`, `## Mitigation`, `## Escalation`, and `## Verification`.

## SK049-R08 — Missing owner

`owner` must name a responsible team rather than being blank or `TBD`.
