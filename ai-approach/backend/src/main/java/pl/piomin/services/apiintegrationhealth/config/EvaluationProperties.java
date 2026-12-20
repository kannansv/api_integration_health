package pl.piomin.services.apiintegrationhealth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Map;

@ConfigurationProperties("app.evaluation")
public class EvaluationProperties {
    private Duration staleAfter;
    private long minimumSampleCount;
    private double degradedErrorRate;
    private double unhealthyErrorRate;
    private long degradedP95LatencyMs;
    private Map<String, ThresholdOverride> overrides = Map.of();

    public Duration staleAfter() {
        return staleAfter;
    }

    public void setStaleAfter(Duration staleAfter) {
        this.staleAfter = staleAfter;
    }

    public long minimumSampleCount() {
        return minimumSampleCount;
    }

    public void setMinimumSampleCount(long minimumSampleCount) {
        this.minimumSampleCount = minimumSampleCount;
    }

    public double degradedErrorRate() {
        return degradedErrorRate;
    }

    public void setDegradedErrorRate(double degradedErrorRate) {
        this.degradedErrorRate = degradedErrorRate;
    }

    public double unhealthyErrorRate() {
        return unhealthyErrorRate;
    }

    public void setUnhealthyErrorRate(double unhealthyErrorRate) {
        this.unhealthyErrorRate = unhealthyErrorRate;
    }

    public long degradedP95LatencyMs() {
        return degradedP95LatencyMs;
    }

    public void setDegradedP95LatencyMs(long degradedP95LatencyMs) {
        this.degradedP95LatencyMs = degradedP95LatencyMs;
    }

    public Map<String, ThresholdOverride> overrides() {
        return overrides;
    }

    public void setOverrides(Map<String, ThresholdOverride> overrides) {
        this.overrides = overrides == null ? Map.of() : Map.copyOf(overrides);
    }

    public EvaluationProperties() {
    }

    public EvaluationProperties(Duration staleAfter, long minimumSampleCount, double degradedErrorRate,
                                double unhealthyErrorRate, long degradedP95LatencyMs) {
        this(staleAfter, minimumSampleCount, degradedErrorRate, unhealthyErrorRate,
                degradedP95LatencyMs, Map.of());
    }

    public EvaluationProperties(Duration staleAfter, long minimumSampleCount, double degradedErrorRate,
                                double unhealthyErrorRate, long degradedP95LatencyMs,
                                Map<String, ThresholdOverride> overrides) {
        this.staleAfter = staleAfter;
        this.minimumSampleCount = minimumSampleCount;
        this.degradedErrorRate = degradedErrorRate;
        this.unhealthyErrorRate = unhealthyErrorRate;
        this.degradedP95LatencyMs = degradedP95LatencyMs;
        this.overrides = overrides == null ? Map.of() : Map.copyOf(overrides);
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

    public static class ThresholdOverride {
        private Duration staleAfter;
        private Long minimumSampleCount;
        private Double degradedErrorRate;
        private Double unhealthyErrorRate;
        private Long degradedP95LatencyMs;

        public ThresholdOverride() {
        }

        public ThresholdOverride(Duration staleAfter, Long minimumSampleCount, Double degradedErrorRate,
                                 Double unhealthyErrorRate, Long degradedP95LatencyMs) {
            this.staleAfter = staleAfter;
            this.minimumSampleCount = minimumSampleCount;
            this.degradedErrorRate = degradedErrorRate;
            this.unhealthyErrorRate = unhealthyErrorRate;
            this.degradedP95LatencyMs = degradedP95LatencyMs;
        }

        public Duration staleAfter() {
            return staleAfter;
        }

        public void setStaleAfter(Duration staleAfter) {
            this.staleAfter = staleAfter;
        }

        public Long minimumSampleCount() {
            return minimumSampleCount;
        }

        public void setMinimumSampleCount(Long minimumSampleCount) {
            this.minimumSampleCount = minimumSampleCount;
        }

        public Double degradedErrorRate() {
            return degradedErrorRate;
        }

        public void setDegradedErrorRate(Double degradedErrorRate) {
            this.degradedErrorRate = degradedErrorRate;
        }

        public Double unhealthyErrorRate() {
            return unhealthyErrorRate;
        }

        public void setUnhealthyErrorRate(Double unhealthyErrorRate) {
            this.unhealthyErrorRate = unhealthyErrorRate;
        }

        public Long degradedP95LatencyMs() {
            return degradedP95LatencyMs;
        }

        public void setDegradedP95LatencyMs(Long degradedP95LatencyMs) {
            this.degradedP95LatencyMs = degradedP95LatencyMs;
        }
    }

    public record Thresholds(Duration staleAfter, long minimumSampleCount, double degradedErrorRate,
                             double unhealthyErrorRate, long degradedP95LatencyMs) {
    }
}
