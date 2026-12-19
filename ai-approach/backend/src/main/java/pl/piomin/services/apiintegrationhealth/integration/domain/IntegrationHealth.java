package pl.piomin.services.apiintegrationhealth.integration.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class IntegrationHealth {
    private final Map<String, HealthStatus> statuses = new HashMap<>();
    private boolean alertOpen;
    private HealthStatus alertSeverity;

    private IntegrationHealth() {
    }

    public static IntegrationHealth replay(List<IntegrationHealthEvent> history) {
        IntegrationHealth aggregate = new IntegrationHealth();
        history.forEach(aggregate::apply);
        return aggregate;
    }

    public List<IntegrationHealthEvent> evaluate(HealthSnapshot snapshot) {
        List<IntegrationHealthEvent> events = new ArrayList<>();
        events.add(IntegrationEvaluated.from(snapshot));
        boolean shouldAlert = "1h".equals(snapshot.window())
            && (snapshot.status() == HealthStatus.UNHEALTHY || snapshot.status() == HealthStatus.DEGRADED);
        if (shouldAlert && (!alertOpen || alertSeverity != snapshot.status())) {
            events.add(new AlertOpened(snapshot.integrationId(), snapshot.status(), snapshot.reason(), snapshot.evaluatedAt()));
        } else if (!shouldAlert && alertOpen) {
            events.add(new AlertResolved(snapshot.integrationId(), snapshot.evaluatedAt()));
        }
        return List.copyOf(events);
    }

    public List<IntegrationHealthEvent> explain(String integrationId, String summary, List<String> causes,
                                                 List<String> checks, List<String> evidenceReferences,
                                                 String model, Instant generatedAt) {
        HealthStatus status = statuses.getOrDefault("1h", HealthStatus.UNKNOWN);
        if (status != HealthStatus.DEGRADED && status != HealthStatus.UNHEALTHY) {
            throw new DomainRuleException("Explanations are only available for degraded or unhealthy integrations");
        }
        return List.of(new ExplanationGenerated(integrationId, summary, causes, checks, evidenceReferences,
            model, generatedAt));
    }

    public List<IntegrationHealthEvent> recordFeedback(String integrationId, String feedback, Instant submittedAt) {
        HealthStatus status = statuses.getOrDefault("1h", HealthStatus.UNKNOWN);
        if (status != HealthStatus.DEGRADED && status != HealthStatus.UNHEALTHY) {
            throw new DomainRuleException("Feedback is only available for integrations with an AI explanation");
        }
        return List.of(new FeedbackRecorded(integrationId, feedback, submittedAt));
    }

    private void apply(IntegrationHealthEvent event) {
        switch (event) {
            case IntegrationEvaluated evaluated -> statuses.put(evaluated.window(), evaluated.status());
            case AlertOpened opened -> {
                alertOpen = true;
                alertSeverity = opened.severity();
            }
            case AlertResolved ignored -> {
                alertOpen = false;
                alertSeverity = null;
            }
            case ExplanationGenerated ignored -> { }
            case FeedbackRecorded ignored -> { }
        }
    }
}