# API Integration Health — Code Generation Brief

## Objective

Build an operations dashboard for an HR platform that integrates with payroll, e-signature, applicant tracking (ATS), directory sync, and notification providers on behalf of customer tenants. Ops currently learns about failures through support tickets, often days later. The dashboard must show which tenant/provider integrations appear healthy, degraded, unhealthy, or unknown, explain the evidence, and help ops investigate without reading raw logs.

This brief defines the non-AI implementation: deterministic rules and thresholds are the complete health evaluator.

## Assumptions and scope

- Request logs are available for each integration and can be exported or streamed into this system.
- A request event can be associated with a tenant, provider integration, operation, and timestamp. If a field is unavailable, preserve it as unknown rather than inventing it.
- This is an internal operations product, not a customer-facing status page.
- Do not perform automated remediation in the first version.
- Provider-specific thresholds and expected traffic patterns must be configurable. Do not hard-code one definition of healthy for every provider.
- Build an MVP with a replaceable log-source adapter. Choose a practical implementation stack already present in the repository; if none exists, document and use a conventional, maintainable stack.

## User outcomes

An ops user should be able to:

- Scan a morning overview and identify integrations needing attention.
- Filter by status, provider, tenant, and time window.
- See why an integration has its status, including counts, rates, time windows, and last success.
- Open a detail view with trends and sanitized representative errors.
- Distinguish no traffic from healthy traffic and distinguish stale telemetry from provider failure.
- Find a likely next investigation step or runbook link.

## Architecture

```text
Provider/API request logs
        ↓
Source adapter (batch or streaming)
        ↓
Parse, normalize, redact, validate
        ↓
Normalized request events ───────→ dead-letter/quarantine for invalid events
        ↓
Event store / searchable log store
        ↓
Windowed aggregation by tenant + provider + operation
        ↓
Deterministic health evaluator
        ├──→ statuses, evidence, alerts
                         ↓
                Ops API and dashboard
```

### Components

1. **Log source adapter:** Abstract ingestion behind an interface so local sample data, file/JSONL input, or a production log stream can be swapped without changing health logic. Support replay and idempotency using a stable event ID or request ID plus source identity.
2. **Normalizer:** Map source-specific records into the canonical event schema below. Parse timestamps as UTC. Categorize outcomes and errors. Redact credentials, tokens, signatures, request/response bodies, and unnecessary personal data before persistence.
3. **Validation and quarantine:** Validate required fields, retain the source reference, and put malformed records into a dead-letter path with a reason. Invalid events must not disappear silently or count as successful requests.
4. **Event storage:** Persist normalized events with a retention policy. Keep a searchable reference to source logs when possible. Avoid duplicating sensitive payloads.
5. **Aggregation:** Compute rolling metrics grouped by tenant, provider integration, and operation. Preserve provider-level summaries while allowing tenant-level drill-down.
6. **Health evaluator:** Evaluate configurable rules on a schedule and/or after ingestion. Persist each evaluation with rule version, evaluation time, status, and evidence so decisions are explainable and reproducible.
7. **Alerting:** Emit a notification only for configured transitions or sustained conditions. Deduplicate repeated alerts and support resolution notifications. Keep alert delivery behind an interface.
8. **Ops API and dashboard:** Provide overview, detail, filtering, trends, evidence, and links to runbooks or source logs. Include last data received time so ingestion failure is visible.

## Canonical request event

Use a typed schema equivalent to:

```json
{
  "event_id": "stable-unique-id",
  "timestamp": "2026-12-05T10:15:30Z",
  "tenant_id": "tenant-123",
  "provider": "payroll_vendor",
  "integration_id": "integration-456",
  "operation": "employee_upsert",
  "direction": "outbound",
  "environment": "production",
  "http_status": 429,
  "outcome": "failure",
  "error_category": "rate_limited",
  "error_code": "optional-provider-code",
  "latency_ms": 840,
  "retry_count": 2,
  "correlation_id": "optional-safe-reference",
  "source_ref": "optional-log-reference"
}
```

Requirements:

- `tenant_id`, `provider`, `integration_id`, and `timestamp` must be nullable/unknown-capable in ingestion when the source lacks them; surface data-quality impact instead of fabricating values.
- `outcome` should use a documented enum such as `success`, `failure`, `timeout`, `unknown`.
- `error_category` should use a controlled taxonomy where possible: `authentication`, `authorization`, `rate_limited`, `provider_5xx`, `network_timeout`, `connection`, `validation`, `configuration`, `unknown`.
- Do not store authorization headers, access tokens, secrets, full payloads, or raw personally identifiable information in normalized events.

## Metrics and health policy

Compute at least these values per grouping and time window:

- Request count and successful request count.
- Failed request count and error rate.
- Counts by error category and HTTP status class.
- p50/p95 latency when sample size permits.
- Retry count/rate.
- Last successful request timestamp.
- Last observed request and last ingestion timestamp.
- Data-quality counts and telemetry freshness.

Support at least 15-minute, 1-hour, 24-hour, and 7-day windows. Use configurable minimum sample counts and persistence periods to avoid treating one transient event as a widespread outage.

### Initial status definitions

Implement configurable defaults, label them as starting values, and make provider/operation overrides possible. Suggested initial rules:

- **Healthy:** Telemetry is fresh, evidence is sufficient, and success rate/latency are within configured limits; or a configured synthetic check recently succeeded when normal traffic is absent.
- **Degraded:** A warning threshold is exceeded, latency is elevated, retries are rising, or one failure class is increasing, without meeting the sustained unhealthy rule.
- **Unhealthy:** A high failure-rate threshold is exceeded for a persistence period, repeated authentication/authorization/configuration failures occur, or expected traffic has no successful requests beyond its configured limit.
- **Unknown:** Insufficient traffic/evidence, stale telemetry, missing required dimensions, or no expected traffic and no successful synthetic check.

Do not use a universal “no request for N minutes” rule. Base expected traffic and stale thresholds on provider and tenant configuration. Keep the reason for each status machine-readable and user-readable.

### Error handling guidance

- **401/403:** Usually actionable credential or permission issues; allow a faster unhealthy transition when repeated, and identify affected tenant(s).
- **429:** Track separately as rate limiting; assess volume, retries, and backoff. Do not automatically equate every 429 with a broken integration.
- **5xx/timeouts:** Use rolling rates and persistence to avoid alarming on isolated transient errors.
- **Other 4xx/validation:** Segment by operation and tenant; may indicate payload/schema or customer configuration issues.
- **No recent success:** Compare against expected traffic or a synthetic check, and report low-volume uncertainty honestly.

## Non-AI implementation requirements

- Implement status evaluation as deterministic, unit-testable functions over metric snapshots and versioned configuration.
- Return a status, severity, reason codes, evidence, and evaluated time.
- Example reason codes: `ERROR_RATE_HIGH`, `AUTH_FAILURES_REPEATED`, `LATENCY_ELEVATED`, `RATE_LIMITING`, `NO_RECENT_SUCCESS`, `TELEMETRY_STALE`, `LOW_SAMPLE_SIZE`, `NO_EXPECTED_TRAFFIC`, `DATA_QUALITY_ISSUE`.
- Make thresholds editable through configuration or an admin interface; record who changed them and when if an admin interface exists.
- Include status history and alert deduplication/cooldown behavior.
- Provide a seeded demo dataset with healthy, degraded, unhealthy, unknown, rate-limited, and stale-telemetry cases.

## API sketch

Implement equivalent endpoints or framework routes:

- `GET /api/health-integrations?status=&provider=&tenant=&window=` — overview and filters.
- `GET /api/health-integrations/{integration_id}` — current status, evidence, configuration, and recent history.
- `GET /api/health-integrations/{integration_id}/events?from=&to=&category=` — paginated sanitized events or event references.
- `GET /api/health-integrations/{integration_id}/history?from=&to=` — status and metric history.
- `POST /api/ingest` or a pluggable batch ingestion command — accept or load events with validation and idempotency.

Protect operational endpoints with the product’s existing authentication and authorization model. Restrict access to customer data by role and tenant scope. Avoid exposing raw logs to users who do not already have access.

## Dashboard requirements

### Overview

- Summary counts for healthy, degraded, unhealthy, unknown.
- Sort unhealthy/degraded first, then by severity and recency.
- Integration rows/cards show tenant, provider, status, short reason, error rate, request volume, p95 latency when meaningful, last success, last event, and last telemetry received.
- Filters for status, provider, tenant, and time window; search by tenant/integration.
- Visible “unknown” explanations for low traffic, stale logs, or incomplete data.

### Detail

- Status and its reason codes with thresholds and actual values.
- Error-rate and latency trends across the selected period.
- Error breakdown by category/status code and operation.
- Last success and recent failure timeline.
- Sanitized error examples and source-log links where authorized.
- Status/alert history, relevant runbook, and configuration context.

Design for a quick morning scan: readable status labels, accessible color contrast, and status icons/text so color is not the only indicator.

## Non-functional requirements

- Secure tenant isolation and role-based access consistent with the existing app.
- Make ingestion idempotent; handle duplicate, delayed, and out-of-order events.
- Show pipeline freshness and ingestion errors.
- Use pagination and bounded time ranges for event/detail APIs.
- Add structured application logs and basic metrics for ingestion lag, parse failures, evaluation duration, alert delivery, and failures.
- Keep provider credentials in an existing secret manager; never put credentials in source or generated fixtures.
- Follow existing repository conventions, linting, formatting, migrations, and UI components.

## Suggested data model

Create equivalent tables/collections for:

- `integration_events` — normalized, sanitized request events.
- `integration_config` — provider/tenant/operation expected traffic and thresholds.
- `integration_metric_windows` — aggregate metrics keyed by grouping/window/end time.
- `integration_health_evaluations` — status, reason codes, evidence JSON, rule version, evaluated time.
- `integration_alerts` — transition, delivery state, deduplication key, created/resolved times.

Add indexes for tenant/provider/integration/time and any common filters. Define retention and migration strategy consistent with the host application.

## Acceptance criteria

1. A seeded demo can be launched locally and shows all four statuses with meaningful explanations.
2. A new event can be ingested, normalized, redacted, validated, and reflected in metrics/evaluation without duplicate counting on replay.
3. A malformed event is visible in a quarantine/dead-letter view or report with its validation reason.
4. Ops can filter and sort the overview and drill into an integration’s evidence and trend history.
5. Low traffic and stale telemetry produce `Unknown` or an explicit configured status, never silently `Healthy`.
6. Thresholds vary by provider/operation and each evaluation records the configuration/rule version used.
7. Alerts are deduplicated and support resolution when health recovers.

## Implementation sequence

1. Inspect the repository and reuse its language, framework, database, authentication, and UI conventions.
2. Add canonical schema, ingestion adapter, normalization, redaction, validation, and seeded demo input.
3. Add metric aggregation and deterministic evaluator with configurable rules.
4. Add overview/detail APIs and dashboard with evidence drill-down.
5. Add alert transitions and deduplication behind a pluggable notifier.
6. Add tests for normalization, redaction, idempotency, rule boundaries, missing/stale data, alert deduplication, and AI failure isolation.
7. Document local setup, configuration, threshold tuning, and production integration points.

## Deliverables

- Working implementation following the repository’s existing stack.
- Seeded sample data and local run instructions.
- Configuration examples for thresholds and expected traffic.
- Tests for the acceptance-critical paths above.
- A brief note listing any assumptions made where source logs or product conventions were not available.

---
