package pl.piomin.services.apiintegrationhealth.integration.command;

import pl.piomin.services.apiintegrationhealth.integration.domain.HealthStatus;

import java.util.List;

public record AiEvidence(HealthStatus status, List<String> reasonCodes, double errorRate,
                         long requestVolume, long p95Latency, String window) {
    public AiEvidence {
        reasonCodes = List.copyOf(reasonCodes);
    }
}
