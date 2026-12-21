# API Integration Health Backend

Spring Boot 4.2 / Java 21 API for the React dashboard in `../frontend`. The backend uses Spring MVC and virtual threads, PostgreSQL, and a single-service CQRS + Event Sourcing design. The event store owns health decisions and alert transitions; projections power dashboard queries and are eventually consistent.

## Run Locally

Prerequisites: JDK 21 and Docker Compose.

```powershell
docker compose up -d
$env:DEMO_DATA_ENABLED = "true"
.\gradlew.bat bootRun
```

The demo initializer seeds healthy, degraded, unhealthy, and low-sample unknown integrations by submitting normal validated request events. Leave `DEMO_DATA_ENABLED` unset outside local testing.

The API listens on `http://localhost:8081`. OpenAPI is available at `/v3/api-docs` and Swagger UI at `/swagger-ui/index.html`. Health and build info are exposed at `/actuator/health` and `/actuator/info`.

Database settings can be overridden with `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD`. Defaults are for local development only. Production credentials must come from the deployment secret manager.

## Authentication

The API is an OAuth2 JWT resource server. Configure `JWK_SET_URI` for the identity provider's JWK endpoint. Tokens must contain Keycloak-style `realm_access.roles` with `health-viewer` or `health-editor`, plus a `tenant_ids` string-array claim for tenant-scoped access. The `health-admin` role grants cross-tenant access:

- Viewers can read integrations and history.
- Editors can ingest events and request explanations or submit feedback.
- Viewer/editor access is restricted to exact tenant identifiers in `tenant_ids`; ingestion outside that set returns 403.
- `health-admin` can access all tenants.

The React dashboard accepts a bearer token through the `API` button or `VITE_API_TOKEN`. Configure the UI to acquire that token from the same identity provider. Local development uses the Vite proxy; direct browser access is allowed from `http://localhost:5173` and `http://127.0.0.1:5173`.

## API Contract

- `GET /api/health-integrations?status=&provider=&q=&window=1h&page=0&size=25` — paged overview. `window` accepts `15m`, `1h`, `24h`, or `7d` (also the dashboard labels).
- `GET /api/health-integrations/{integrationId}?window=1h` — integration evidence, trend, current projection version, AI advisory, and allowed actions.
- `GET /api/health-integrations/{integrationId}/history?window=1h&page=0&size=25` — evaluation history for a selected metric window.
- `POST /api/ingest` — ingest sanitized, normalized event batches (maximum 500 records). Duplicate `eventId` values are ignored.
- `POST /api/health-integrations/{integrationId}/explanation` — body `{"version": 4}`. Returns `202` with `CommandResult` when generated; disabled AI returns an explicit `disabled` response, provider/schema failures return `503` without changing status.
- `POST /api/health-integrations/{integrationId}/feedback` — body `{"version": 5, "feedback": "useful", "correction": "..."}`. Returns `202`.

Example ingest request:

```json
{
  "events": [
    {
      "eventId": "payroll-req-0001",
      "integrationId": "payroll-northstar",
      "tenant": "Northstar Labs",
      "provider": "Payroll",
      "operation": "employee_upsert",
      "timestamp": "2026-12-13T10:00:00Z",
      "httpStatus": 200,
      "outcome": "success",
      "errorCategory": "unknown",
      "latencyMs": 120
    }
  ]
}
```

Only normalized telemetry fields are accepted. Do not send request/response bodies, credentials, authorization headers, secrets, or raw PII. Events older than the current metric window can still be ingested; they are not counted in that window.

## Event and Projection Model

- `command.request_events` stores normalized, idempotent telemetry facts.
- `command.event_store` is append-only and stores `IntegrationEvaluated`, alert lifecycle, AI explanation, and feedback events. PostgreSQL rejects updates/deletes.
- Optional operator correction text is stored separately in `command.ai_feedback_correction`, not in an immutable event; restrict access and purge it under the product retention policy.
- One stream per integration key. An integration key is permanently bound to its tenant, provider, and operation to prevent data from mixing across tenants.
- `query.integration_view` has one row per integration/window. `query.health_history` supports trend and status audit queries.
- A scheduled projection processes the global event sequence and advances its checkpoint in the same transaction as the read-model writes. Query immediately after a `202` may return the prior version; poll the `version` until it reaches `CommandResult.version`.
- Deterministic thresholds are configurable under `app.evaluation`; use `overrides.<Provider>` or `overrides.<Provider>.<operation>` for provider/operation-specific defaults. The AI provider sees only status, reason codes, and aggregate metrics. It must cite supplied values; invalid/unsupported references are discarded. AI is disabled by default (`AI_ENABLED=false`).

When AI is enabled, set `AI_ENABLED=true` and `OPENAI_API_KEY` in the environment. `OPENAI_MODEL` selects the configured model. Never commit provider keys. AI output is advisory and does not change health or alerts.

## Tests

```powershell
.\gradlew.bat test
.\gradlew.bat build
```

Unit tests cover threshold decisions and alert lifecycle. Integration tests with PostgreSQL/Testcontainers should be added before production rollout.
