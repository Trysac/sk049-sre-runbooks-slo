# Before & After: Migrating a Noisy Threshold Alert to Multi-Window Burn Rate

## Before (Fails `SK049-R01`, `SK049-R02`, `SK049-R04`, `SK049-R05`, `SK049-R06`, `SK049-R07`, `SK049-R08`)

```yaml
service: checkout
owner: TBD
objective: 99.9
window: 45d
sli:
  good: 'sum(rate(http_requests_total{service="checkout",status!~"5.."}[5m]))'
alerts:
  - alert: CheckoutHighErrorBurnRateFast
    expr: 'http_errors_total > 10'
    severity: info
```

```markdown
# Runbook: CheckoutHighErrorBurnRateFast

## Symptom
Errors are high.

## Mitigation
Restart pods.
```

## After (Passes all `SK049-R01` .. `SK049-R08` checks)

```yaml
service: checkout
owner: payments-sre
objective: 0.999
window: 30d
runbook_dir: runbooks
sli:
  good: 'sum(rate(http_requests_total{service="checkout",status!~"5.."}[5m]))'
  total: 'sum(rate(http_requests_total{service="checkout"}[5m]))'
```

```markdown
# Runbook: CheckoutHighErrorBurnRateFast

## Symptom
Multi-window burn rate exceeds 14.4x over 1h and 5m.

## Impact
2% of the 30-day error budget is burning per hour.

## Diagnosis
Inspect recent rollouts and SLI error ratios.

## Mitigation
Roll back the latest deployment or enable degraded checkout fallback.

## Escalation
Page `payments-sre` primary on-call; escalate to incident commander after 15m.

## Verification
Confirm 5m and 1h burn rates drop below 1.0.
```
