# AI-Assisted API Integration Health — Flow Diagram

```mermaid
flowchart TD
    A[Provider/API request logs] --> B[Log source adapter]
    B --> C[Parse, normalize and redact]
    C --> D{Event valid?}

    D -->|No| E[Quarantine/dead-letter queue]
    D -->|Yes| F[Check event ID and source ID]

    F --> G{Duplicate event?}
    G -->|Yes| H[Ignore duplicate]
    G -->|No| I[Store normalized event]

    I --> J[Aggregate metrics by tenant, provider, operation and window]
    J --> K[Apply deterministic health rules]
    K --> L[Create status, severity and evidence]
    L --> M[Persist health evaluation]
    M --> N{Health status changed?}

    N -->|Yes| O[Check alert cooldown/deduplication]
    O --> P{Alert should be sent?}
    P -->|Yes| Q[Send notification]
    P -->|No| R[Suppress duplicate alert]
    N -->|No| S[No new alert]

    Q --> T[Update overview, detail and history APIs]
    R --> T
    S --> T
    H --> T
    E --> U[Record validation reason and pipeline metrics]

    T --> V{AI explanation requested or status degraded/unhealthy?}
    V -->|No| W[Show deterministic evidence]
    V -->|Yes| X{AI enabled?}

    X -->|No| Y[Show AI unavailable/disabled]
    X -->|Yes| Z[Build sanitized evidence snapshot]

    Z --> AA[Send aggregate metrics and sanitized snippets to LLM]
    AA --> AB{Provider response valid and within timeout?}

    AB -->|No| AC[Log AI failure and return unavailable]
    AB -->|Yes| AD[Validate structured response]
    AD --> AE{Valid response?}

    AE -->|No| AC
    AE -->|Yes| AF[Store model, schema, time and evidence]
    AF --> AG[Show AI explanation as advisory]

    AG --> AH{Operator submits feedback?}
    AH -->|Yes| AI[Persist usefulness or correction]
    AH -->|No| AJ[End]
    AI --> AJ

    W --> AJ
    Y --> AJ
    AC --> AJ
```
