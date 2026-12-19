package pl.piomin.services.apiintegrationhealth.integration.domain;

import java.time.Instant;
import java.util.List;

public record IntegrationEvaluated(String integrationId, String window, String tenant, String provider, String operation,
                                   HealthStatus status, String reason, List<String> reasonCodes, double errorRate,
                                   long requestVolume, long p95Latency, Instant lastSuccess, Instant lastEvent,
                                   Instant telemetryReceived, List<TrendPoint> trend, Instant evaluatedAt)
        implements IntegrationHealthEvent {
    public IntegrationEvaluated {
        reasonCodes = List.copyOf(reasonCodes);
        trend = List.copyOf(trend);
    }

    public static IntegrationEvaluated from(HealthSnapshot snapshot) {
        return new IntegrationEvaluated(snapshot.integrationId(), snapshot.window(), snapshot.tenant(), snapshot.provider(),
                snapshot.operation(), snapshot.status(), snapshot.reason(), snapshot.reasonCodes(),
                snapshot.errorRate(), snapshot.requestVolume(), snapshot.p95Latency(), snapshot.lastSuccess(),
                snapshot.lastEvent(), snapshot.telemetryReceived(), snapshot.trend(), snapshot.evaluatedAt());
    }
}