# Incident Runbook Template & Checklist

Every alert runbook linked from a Prometheus burn-rate alert must include these six sections (`SK049-R07`):

```markdown
# Runbook: <AlertName>

- **Service**: `<service>`
- **Owner**: `<team>`
- **SLO Objective**: `<objective>` over `<window>`

## Symptom
Describe what the multi-window burn-rate alert measures and which user journeys fail.

## Impact
Quantify user impact and how fast the monthly error budget is being consumed.

## Diagnosis
1. Check recent deployments or config changes.
2. Inspect the SLI good and total PromQL queries.
3. Check upstream dependencies and resource saturation.

## Mitigation
1. Roll back recent changes if correlated.
2. Enable degraded fallback or circuit breakers.
3. Scale capacity or shed non-critical load.

## Escalation
1. Page primary on-call for `<team>`.
2. Escalate to the incident commander after 15 minutes if unmitigated.

## Verification
1. Confirm 5m and 30m burn rates drop below `1.0`.
2. Confirm the alert resolves and capture notes for the blameless postmortem.
```
