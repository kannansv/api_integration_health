package pl.piomin.services.apiintegrationhealth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Map;

@ConfigurationProperties("app.evaluation")
public record EvaluationProperties(Duration staleAfter, long minimumSampleCount, double degradedErrorRate,
                                   double unhealthyErrorRate, long degradedP95LatencyMs,
                                   Map<String, ThresholdOverride> overrides) {
    public EvaluationProperties {
        overrides = overrides == null ? Map.of() : Map.copyOf(overrides);
    }

    public EvaluationProperties(Duration staleAfter, long minimumSampleCount, double degradedErrorRate,
                                double unhealthyErrorRate, long degradedP95LatencyMs) {
        this(staleAfter, minimumSampleCount, degradedErrorRate, unhealthyErrorRate, degradedP95LatencyMs, Map.of());
    }

    public Thresholds forIntegration(String provider, String operation) {
        Thresholds defaults = new Thresholds(staleAfter, minimumSampleCount, degradedErrorRate,
                unhealthyErrorRate, degradedP95LatencyMs);
        return apply(apply(defaults, overrides.get(provider)), overrides.get(provider + "." + operation));
    }

    private static Thresholds apply(Thresholds defaults, ThresholdOverride override) {
        if (override == null) {
            return defaults;
        }
        return new Thresholds(
                override.staleAfter() == null ? defaults.staleAfter() : override.staleAfter(),
                override.minimumSampleCount() == null ? defaults.minimumSampleCount() : override.minimumSampleCount(),
                override.degradedErrorRate() == null ? defaults.degradedErrorRate() : override.degradedErrorRate(),
                override.unhealthyErrorRate() == null ? defaults.unhealthyErrorRate() : override.unhealthyErrorRate(),
                override.degradedP95LatencyMs() == null ? defaults.degradedP95LatencyMs() : override.degradedP95LatencyMs());
    }

    public record ThresholdOverride(Duration staleAfter, Long minimumSampleCount, Double degradedErrorRate,
                                    Double unhealthyErrorRate, Long degradedP95LatencyMs) {
    }

    public record Thresholds(Duration staleAfter, long minimumSampleCount, double degradedErrorRate,
                             double unhealthyErrorRate, long degradedP95LatencyMs) {
    }
}
