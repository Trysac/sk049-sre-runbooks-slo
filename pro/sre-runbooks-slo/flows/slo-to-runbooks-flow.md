# Agent Flow: From Static Alerts to Multi-Window Burn-Rate SLOs

## Step 1 — Gather Service Inputs

Ask for or extract from existing manifests:
- `service`: Canonical service name (e.g., `checkout`).
- `owner`: On-call team identifier (e.g., `payments-sre`).
- `sli`: Availability (`status!~"5.."`) or latency histogram (`le="0.25"`).
- `objective`: Target ratio in `(0, 1)` (e.g., `0.999`).

## Step 2 — Scaffold and Validate `slo.yaml`

1. Run `sloctl init --service <service> --sli availability --out slo.yaml`.
2. Run `sloctl validate slo.yaml --format json`.
3. Fix any `SK049-R01`, `SK049-R02`, `SK049-R03`, or `SK049-R08` findings.

## Step 3 — Generate Recording and Alert Rules

1. Run `sloctl rules slo.yaml --out rules.yaml`.
2. Verify that recording rules cover `5m`, `30m`, `1h`, `6h`, and `3d` and alerts cover `14.4x` (`1h/5m`), `6x` (`6h/30m`), and `1x` (`3d/6h`).

## Step 4 — Generate and Customize Runbooks

1. For each alert in `rules.yaml`, run `sloctl runbook slo.yaml --alert <AlertName> --out runbooks`.
2. Tailor `## Diagnosis` and `## Mitigation` using `references/incident-archetypes.md`.
3. Re-run `sloctl validate slo.yaml --format md` and confirm `Status: PASS` (exit code `0`).
