# Pro Test Case Matrix (30 Cases)

| # | Scenario | Input Summary | Expected Finding / Outcome |
| --- | --- | --- | --- |
| 01 | Availability 99.9% at 30d | `objective: 0.999`, `window: 30d` | Exit `0`; factors `14.4`, `6`, `1` |
| 02 | Availability 99.95% at 28d | `objective: 0.9995`, `window: 28d` | Exit `0`; fast threshold `0.0072` |
| 03 | Latency histogram 99% at 30d | `le="0.25"` bucket / count | Exit `0`; fast threshold `0.144` |
| 04 | Availability 99.5% at 7d | `objective: 0.995`, `window: 7d` | Exit `0`; fast threshold `0.072` |
| 05 | Availability 99.99% at 90d | `objective: 0.9999`, `window: 90d` | Exit `0`; fast threshold `0.00144` |
| 06 | Objective > 1 (`1.2`) | `objective: 1.2` | Exit `1`; `SK049-R01` |
| 07 | Objective as percentage (`99.9`) | `objective: 99.9` | Exit `1`; `SK049-R01` |
| 08 | Objective zero (`0.0`) | `objective: 0.0` | Exit `1`; `SK049-R01` |
| 09 | Objective negative (`-0.5`) | `objective: -0.5` | Exit `1`; `SK049-R01` |
| 10 | Objective equal to `1.0` | `objective: 1.0` | Exit `1`; `SK049-R01` |
| 11 | Missing `sli.total` | `sli.good` only | Exit `1`; `SK049-R02` |
| 12 | Missing `sli.good` | `sli.total` only | Exit `1`; `SK049-R02` |
| 13 | Both SLI queries empty | `good: ""`, `total: ""` | Exit `1`; `SK049-R02` |
| 14 | Unsupported window `45d` | `window: 45d` | Exit `1`; `SK049-R03` |
| 15 | Unsupported window `1y` | `window: 1y` | Exit `1`; `SK049-R03` |
| 16 | Unsupported window `24h` | `window: 24h` | Exit `1`; `SK049-R03` |
| 17 | Alert with empty `runbook` field | `runbook: ""` | Exit `1`; `SK049-R04` |
| 18 | Alert pointing to missing file | `runbook: runbooks/missing.md` | Exit `1`; `SK049-R04` |
| 19 | Static error count alert | `expr: http_errors > 50` | Exit `1`; `SK049-R05` |
| 20 | Single-window rate alert | `expr: ratio_rate5m > 0.0144` | Exit `1`; `SK049-R05` |
| 21 | Fast page alert with `info` | `severity: info` on Fast burn | Exit `1`; `SK049-R06` |
| 22 | Slow page alert with `warning` | `severity: warning` on Slow burn | Exit `1`; `SK049-R06` |
| 23 | Runbook missing `Escalation` | 5 of 6 headings present | Exit `1`; `SK049-R07` |
| 24 | Runbook missing `Verification` | 5 of 6 headings present | Exit `1`; `SK049-R07` |
| 25 | Runbook missing `Symptom` & `Impact` | 4 of 6 headings present | Exit `1`; `SK049-R07` |
| 26 | Runbook with Spanish headings | `## Síntoma` .. `## Verificación` | Exit `0`; passes `SK049-R07` |
| 27 | Owner is empty string | `owner: ""` | Exit `1`; `SK049-R08` |
| 28 | Owner is `TBD` | `owner: TBD` | Exit `1`; `SK049-R08` |
| 29 | Owner is `unassigned` | `owner: unassigned` | Exit `1`; `SK049-R08` |
| 30 | Malformed YAML with tab indentation | Tab character in `slo.yaml` | Exit `2`; usage error |
