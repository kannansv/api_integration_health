---
name: AI-Assisted API Integration Health
description: "AI-assisted implementation instructions for API Integration Health. Use after the deterministic, non-AI health implementation exists."
tools: [read, search, edit, execute, todo]
---

# API Integration Health — AI-Assisted Implementation Brief

## Scope

Add an optional AI explanation layer to the existing deterministic API Integration Health implementation.

The deterministic health evaluator, metrics, statuses, evidence, thresholds, configuration, and alert transitions remain authoritative. AI must not set or suppress health status and must not create or resolve alerts.

## AI Explanation Service

- Runs only after deterministic rules evaluate an integration.
- Initially run for degraded or unhealthy integrations, or for explicit operator requests.
- Accept sanitized aggregate metrics, reason codes, error-category counts, status-code counts, and a small number of sanitized error snippets.
- Never send credentials, tokens, authorization headers, full request/response payloads, raw PII, or unrelated tenant data.
- Return structured output:
  - Short summary
  - Evidence references
  - Plausible causes with confidence or uncertainty
  - Suggested investigation checks
  - Explicit advisory statement
- Cite only supplied metric windows and values. Do not permit unsupported claims.
- Handle model outages, timeouts, malformed responses, and rate limits without affecting the dashboard or health evaluation.
- Store the model identifier, prompt/schema version, generated time, and evidence snapshot.
- Offer operator feedback: useful/not useful and an optional correction.
- Do not execute actions or changes. Future action-taking requires separate design and explicit human approval.

For the MVP, use an LLM only for evidence summaries and suggested checks. Statistical anomaly detection remains optional and must be validated against confirmed incidents before it affects alerts or status.

## API

- `POST /api/health-integrations/{integration_id}/explanation` — generate or return an on-demand explanation.
- Return a clear `disabled`, `unavailable`, or `timeout` result when AI is disabled or cannot run.
- Keep this endpoint behind the existing authentication and tenant authorization model.

## Dashboard

- Display AI text only as a clearly labeled advisory preview.
- Never replace or visually obscure deterministic status evidence.
- Show a disclaimer that plausible causes are hypotheses, not confirmed diagnoses.
- Include likely causes, suggested checks, generated time, model/schema metadata, and operator feedback controls.
- Preserve all existing overview, detail, history, evidence, filtering, and runbook functionality when AI is unavailable.

## Data Model

Create an `ai_explanations` table or collection containing:

- Integration and evaluation references
- Structured response
- Model identifier
- Prompt/schema version
- Evidence snapshot
- Generated time
- Feedback and optional correction

Keep the table separate from health evaluations and alert records.

## Feature Flags and Provider Interface

- Put AI behind a feature flag.
- Abstract the model provider behind a replaceable interface.
- Make the interface support disable, timeout, retry-limit, and structured-output validation behavior.
- Never place provider credentials in source files or fixtures; use the existing secret manager.

## Failure Isolation

- AI failure must not change status, create or suppress alerts, or block API/dashboard responses.
- Invalid provider output must be discarded or stored as a failure record, never rendered as authoritative evidence.
- Add structured logs and metrics for AI failures, latency, timeouts, rate limits, and malformed output.

## Security and Redaction

- Build AI input from already sanitized metric snapshots and sanitized snippets.
- Reapply redaction before model calls.
- Do not send raw logs or sensitive payload fields.
- Restrict explanations by tenant and role scope.

## Acceptance Criteria

1. AI runs only after a deterministic evaluation.
2. AI cannot alter status or alert behavior.
3. AI outage, timeout, or malformed output leaves the dashboard and deterministic rules operational.
4. Generated text is clearly advisory and cites only supplied evidence.
5. Explanation data records model, schema, time, and evidence snapshot.
6. Operator feedback is persisted.
7. No secrets or PII are sent to or stored from the AI provider.

## Tests

Test:

- Degraded/unhealthy trigger behavior
- Explicit user-request behavior
- AI disabled and unavailable behavior
- Provider timeout and rate-limit behavior
- Invalid structured output
- Deterministic status and alert isolation
- Redaction before model input
- Evidence-reference validation
- Tenant and role authorization
- Explanation audit metadata and feedback persistence
