package pl.piomin.services.apiintegrationhealth.integration.command;

import java.time.Instant;
import java.util.List;

public record IntegrationMetrics(String integrationId, String window, String tenant, String provider, String operation,
                                long requestVolume, long failureCount, long authenticationFailures,
                                double errorRate, long p95Latency, Instant lastSuccess, Instant lastEvent,
                                Instant telemetryReceived, List<MetricTrendPoint> trend) {
    public IntegrationMetrics {
        trend = List.copyOf(trend);
    }
}