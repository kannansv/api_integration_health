package pl.piomin.services.apiintegrationhealth.integration.domain;

import java.time.Instant;
import java.util.List;

public record HealthSnapshot(
        String integrationId,
        String window,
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
        Instant evaluatedAt) {

    public HealthSnapshot {
        reasonCodes = List.copyOf(reasonCodes);
        trend = List.copyOf(trend);
    }
}