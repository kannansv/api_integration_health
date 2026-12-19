# AI-Assisted API Integration Health — Component Diagram

```mermaid
flowchart TB
    Ops[Operations User]

    subgraph Dashboard[Operations Dashboard]
        Overview[Overview and Filtering]
        Detail[Integration Detail]
        Feedback[Operator Feedback]
    end

    subgraph API[Ops API]
        HealthAPI[Health and History API]
        ExplanationAPI[AI Explanation API]
        IngestAPI[Event Ingestion API]
    end

    subgraph Telemetry[Deterministic Health Pipeline]
        Adapter[Log Source Adapter]
        Normalizer[Normalizer and Redactor]
        Quarantine[Dead-letter / Quarantine]
        EventStore[(Sanitized Event Store)]
        Aggregator[Windowed Aggregator]
        Evaluator[Deterministic Health Evaluator]
        Evidence[(Metrics and Evaluations)]
        Alerts[Alert Service]
        Notifier[Notifier Interface]
    end

    subgraph AI[Optional AI Explanation Extension]
        FeatureFlag[AI Feature Flag]
        PromptBuilder[Sanitized Prompt Builder]
        Provider[Replaceable LLM Provider Interface]
        Validator[Structured Output Validator]
        AIStore[(AI Explanations and Feedback)]
    end

    Source[Provider / API Request Logs] --> Adapter
    Adapter --> Normalizer
    Normalizer --> Quarantine
    Normalizer --> EventStore
    EventStore --> Aggregator
    Aggregator --> Evaluator
    Evaluator --> Evidence
    Evaluator --> Alerts
    Alerts --> Notifier
    Evidence --> HealthAPI

    IngestAPI --> Adapter

    Ops --> Overview
    Ops --> Detail
    Ops --> Feedback
    Overview --> HealthAPI
    Detail --> HealthAPI

    HealthAPI -->|Deterministic status and evidence| Detail
    Detail --> ExplanationAPI
    ExplanationAPI --> FeatureFlag
    FeatureFlag --> PromptBuilder
    Evidence --> PromptBuilder
    PromptBuilder -->|Sanitized metrics and snippets only| Provider
    Provider --> Validator
    Validator -->|Validated advisory explanation| AIStore
    AIStore --> ExplanationAPI
    Feedback --> ExplanationAPI
    ExplanationAPI --> Detail
```
