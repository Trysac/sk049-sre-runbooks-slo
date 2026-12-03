# Blameless Incident Postmortem Template

- **Service**: `<service>`
- **Incident Date**: `<YYYY-MM-DD>`
- **Authors**: `<on-call engineers>`
- **Error Budget Consumed**: `<percentage>` of `<window>` budget

## Executive Summary

Summarize the customer impact, duration, root triggers, and how the multi-window burn-rate alert detected the issue.

## Timeline (UTC)

- `HH:MM` — Change or trigger started.
- `HH:MM` — `1h/5m` fast burn-rate alert paged on-call.
- `HH:MM` — Mitigation applied per runbook.
- `HH:MM` — `5m` burn rate dropped below `1.0` and alert resolved.

## Contributing Factors (Blameless)

Describe systemic conditions, missing safeguards, or capacity assumptions without blaming individuals.

## What Went Well vs. Where We Got Lucky

- Runbook steps that worked as written.
- Gaps discovered in observability or automation.

## Action Items

| Action | Type (Prevent / Detect / Mitigate) | Owner | Target Date |
| --- | --- | --- | --- |
| Add canary gate for burn-rate alert | Prevent | `sre-team` | `YYYY-MM-DD` |
