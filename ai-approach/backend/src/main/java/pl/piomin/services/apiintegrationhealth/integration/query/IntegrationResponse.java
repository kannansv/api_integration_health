package pl.piomin.services.apiintegrationhealth.integration.query;

import pl.piomin.services.apiintegrationhealth.integration.domain.HealthStatus;
import pl.piomin.services.apiintegrationhealth.integration.domain.TrendPoint;

import java.time.Instant;
import java.util.List;

public record IntegrationResponse(
        String id,
        String window,
        long version,
        String tenant,
        String provider,
        String operation,
        HealthStatus status,
        String reason,
        List<String> reasonCodes,
        double errorRate,
        long requestVolume,
        long p95Latency,
        Instant lastSuccess,
        Instant lastEvent,
        Instant telemetryReceived,
        List<TrendPoint> trend,
        Explanation explanation,
        boolean activeAlert,
        List<String> allowedActions) {
    public IntegrationResponse {
        reasonCodes = List.copyOf(reasonCodes);
        trend = List.copyOf(trend);
        allowedActions = List.copyOf(allowedActions);
    }

    public record Explanation(String summary, List<String> likelyCauses, List<String> suggestedChecks,
                              List<String> evidenceReferences, Instant generatedAt, String model, String feedback) {
        public Explanation {
            likelyCauses = List.copyOf(likelyCauses);
            suggestedChecks = List.copyOf(suggestedChecks);
            evidenceReferences = List.copyOf(evidenceReferences);
        }
    }
}