# Incident Runbook Archetypes

## 1. Latency Degradation (`latency`)

- **Diagnosis**: Compare p95/p99 histogram buckets (`le="0.25"`) against database query latency and GC pause metrics.
- **Mitigation**: Shed expensive queries, enable read replicas or caching, and lower downstream timeouts.

## 2. Resource Saturation (`saturation`)

- **Diagnosis**: Inspect CPU throttling, memory working set, connection pool utilization, and queue depth.
- **Mitigation**: Scale horizontal pod autoscaler floor, apply per-client rate limits, and drain stuck workers.

## 3. Downstream Dependency Outage (`dependency`)

- **Diagnosis**: Check error rates segmented by upstream client (`http_client_requests_total{host="payments.example.com"}`).
- **Mitigation**: Open the circuit breaker, serve cached or gracefully degraded responses, and contact the dependency owner.

## 4. Failed Deployment (`deployment`)

- **Diagnosis**: Correlate the burn-rate spike timestamp with recent container image tags or feature flag flips.
- **Mitigation**: Execute immediate rollback to the previous digest and disable the offending feature flag.
