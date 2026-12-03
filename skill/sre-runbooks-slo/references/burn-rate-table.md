# Multi-Window Burn-Rate Factors

Standard Google SRE Workbook multi-window, multi-burn-rate tiers for a 30-day rolling window:

| Tier | Long Window | Short Window | Burn Factor | Budget Consumed | Severity | Action |
| --- | --- | --- | --- | --- | --- | --- |
| Fast Page | `1h` | `5m` | `14.4` | 2% in 1 hour | `critical` | Page immediately |
| Slow Page | `6h` | `30m` | `6.0` | 5% in 6 hours | `critical` | Page on-call |
| Ticket | `3d` | `6h` | `1.0` | 10% in 3 days | `warning` | Open next-day ticket |

## Error Rate Threshold Formula

```text
error_budget = 1 - objective
threshold    = error_budget * burn_factor
```

Example for `objective = 0.999` (`error_budget = 0.001`):

- Fast Page (`14.4x`): `0.001 * 14.4 = 0.0144` (1.44% error ratio in both `1h` and `5m`).
- Slow Page (`6.0x`): `0.001 * 6.0 = 0.006` (0.6% error ratio in both `6h` and `30m`).
- Ticket (`1.0x`): `0.001 * 1.0 = 0.001` (0.1% error ratio in both `3d` and `6h`).
