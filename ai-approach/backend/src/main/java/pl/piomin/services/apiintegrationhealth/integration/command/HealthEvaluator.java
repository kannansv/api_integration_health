package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.stereotype.Component;
import pl.piomin.services.apiintegrationhealth.config.EvaluationProperties;
import pl.piomin.services.apiintegrationhealth.integration.domain.HealthSnapshot;
import pl.piomin.services.apiintegrationhealth.integration.domain.HealthStatus;
import pl.piomin.services.apiintegrationhealth.integration.domain.TrendPoint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class HealthEvaluator {
    private final EvaluationProperties properties;

    public HealthEvaluator(EvaluationProperties properties) {
        this.properties = properties;
    }

    public HealthSnapshot evaluate(IntegrationMetrics metrics, Instant evaluatedAt) {
        EvaluationProperties.Thresholds thresholds = properties.forIntegration(metrics.provider(), metrics.operation());
        List<String> reasons = new ArrayList<>();
        HealthStatus status;
        String reason;
        if (metrics.telemetryReceived() == null || metrics.telemetryReceived().isBefore(evaluatedAt.minus(thresholds.staleAfter()))) {
            status = HealthStatus.UNKNOWN;
            reason = "Telemetry is stale for this provider";
            reasons.add("TELEMETRY_STALE");
        } else if (metrics.requestVolume() == 0) {
            status = HealthStatus.UNKNOWN;
            reason = "No requests in the selected window";
            reasons.add("NO_EXPECTED_TRAFFIC");
        } else if (metrics.authenticationFailures() >= 3) {
            status = HealthStatus.UNHEALTHY;
            reason = "Repeated authentication failures";
            reasons.add("AUTH_FAILURES_REPEATED");
        } else if (metrics.requestVolume() < thresholds.minimumSampleCount()) {
            status = HealthStatus.UNKNOWN;
            reason = "Not enough requests to determine integration health";
            reasons.add("LOW_SAMPLE_SIZE");
        } else if (metrics.errorRate() >= thresholds.unhealthyErrorRate()) {
            status = HealthStatus.UNHEALTHY;
            reason = "Error rate is above the unhealthy threshold";
            reasons.add("ERROR_RATE_HIGH");
        } else if (metrics.errorRate() >= thresholds.degradedErrorRate()) {
            status = HealthStatus.DEGRADED;
            reason = "Error rate is above the warning threshold";
            reasons.add("ERROR_RATE_HIGH");
        } else if (metrics.p95Latency() >= thresholds.degradedP95LatencyMs()) {
            status = HealthStatus.DEGRADED;
            reason = "p95 latency is above the warning threshold";
            reasons.add("LATENCY_ELEVATED");
        } else {
            status = HealthStatus.HEALTHY;
            reason = "Success rate and latency are within configured limits";
            reasons.add("WITHIN_CONFIGURED_LIMITS");
        }

        List<TrendPoint> trend = metrics.trend().stream()
                .map(point -> new TrendPoint(point.time(), point.errorRate(), point.p95Latency()))
                .toList();
        return new HealthSnapshot(metrics.integrationId(), metrics.window(), metrics.tenant(), metrics.provider(), metrics.operation(),
                status, reason, reasons, metrics.errorRate(), metrics.requestVolume(), metrics.p95Latency(),
                metrics.lastSuccess(), metrics.lastEvent(), metrics.telemetryReceived(), trend, evaluatedAt);
    }
}