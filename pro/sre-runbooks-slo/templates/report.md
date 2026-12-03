# SLO & Runbook Readiness Report: `{{service}}`

- **Owner**: `{{owner}}`
- **Objective**: `{{objective}}` over `{{window}}`
- **Validation Status**: `{{status}}`

## Multi-Window Burn-Rate Thresholds

| Tier | Windows | Factor | Error Threshold | Severity | Runbook |
| --- | --- | --- | --- | --- | --- |
| Fast Page | `1h` / `5m` | `14.4x` | `{{fast_threshold}}` | `critical` | `{{fast_runbook}}` |
| Slow Page | `6h` / `30m` | `6.0x` | `{{slow_threshold}}` | `critical` | `{{slow_runbook}}` |
| Ticket | `3d` / `6h` | `1.0x` | `{{ticket_threshold}}` | `warning` | `{{ticket_runbook}}` |

## Validation Findings

| Rule | Severity | Location | Message |
| --- | --- | --- | --- |
| `{{rule_id}}` | `{{severity}}` | `{{file}}:{{line}}` | `{{message}}` |
