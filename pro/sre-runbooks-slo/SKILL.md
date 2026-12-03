---
name: sre-runbooks-slo
description: "Write incident runbooks and define SLOs; generate Prometheus multi-window burn-rate alert and recording rules from a YAML SLO, with runbook links and validation. File-only, no metrics access."
---

# SRE Runbooks & Multi-Window Burn-Rate SLOs (Pro)

## When to use

- Replace noisy static Prometheus alerts with multi-window burn-rate recording and alert rules (`1h/5m` at `14.4x`, `6h/30m` at `6x`, `3d/6h` at `1x`).
- Author incident runbooks tailored to latency spikes, resource saturation, downstream dependency outages, or failed deployments.
- Validate `slo.yaml`, Prometheus rules, and runbook Markdown files against all eight rules (`SK049-R01` .. `SK049-R08`).
- Produce blameless postmortems and executive validation reports.

## Full agent workflow

1. **Discover service & SLI**: Determine whether the user-facing reliability boundary is availability (`status!~"5.."`) or latency (`_bucket` vs `_count`).
2. **Initialize `slo.yaml`**: Populate `service`, `owner`, `objective` in `(0, 1)`, `window` (`28d` or `30d`), and `sli.good` / `sli.total`.
3. **Validate all 8 rules**: Run `sh pro/sre-runbooks-slo/scripts/audit-slo.sh slo.yaml` or `sloctl validate slo.yaml --format json`.
4. **Generate Prometheus rules**: Run `sloctl rules slo.yaml --out rules.yaml` to create `5m`, `30m`, `1h`, `6h`, and `3d` recording rules and multi-window alerts.
5. **Generate incident runbooks**: Create one runbook per alert using `sloctl runbook` and enrich Diagnosis/Mitigation from `references/incident-archetypes.md`.
6. **Verify runbook links & sections**: Confirm every `runbook_url` resolves on disk and contains `Symptom`, `Impact`, `Diagnosis`, `Mitigation`, `Escalation`, and `Verification`.
7. **Deliver package**: Provide `rules.yaml`, `runbooks/*.md`, the blameless postmortem template (`references/postmortem-template.md`), and a validation summary (`templates/report.md`).
