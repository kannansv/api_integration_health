## Architecture
style: cqrs-event-sourcing
scope: Integration Health, Alert Lifecycle, AI Explanation Feedback
topology: single-service
transport: in-process
read-store: postgresql
event-store: postgresql

Backend implementation uses Spring Boot MVC with Java 21 virtual threads, following the repository Spring conventions. The AI API is advisory only; deterministic health evaluation remains authoritative. UI query projections are eventually consistent with event-sourced commands.
