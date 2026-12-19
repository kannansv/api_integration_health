package pl.piomin.services.apiintegrationhealth.integration.command;

import org.junit.jupiter.api.Test;
import pl.piomin.services.apiintegrationhealth.integration.domain.HealthStatus;
import pl.piomin.services.apiintegrationhealth.integration.query.EvaluationProperties;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HealthEvaluatorTest {
    private final HealthEvaluator evaluator = new HealthEvaluator(
            new EvaluationProperties(Duration.ofMinutes(30), 5, 5.0, 15.0, 1500));

    @Test
    void lowSampleCountIsUnknown() {
        var now = Instant.now();
        var metrics = new IntegrationMetrics("payroll-a", "1h", "Northstar", "Payroll", "employee_upsert",
                2, 0, 0, 0.0, 120, now, now, now, List.of());

        assertThat(evaluator.evaluate(metrics, now).status()).isEqualTo(HealthStatus.UNKNOWN);
        assertThat(evaluator.evaluate(metrics, now).reasonCodes()).contains("LOW_SAMPLE_SIZE");
    }

    @Test
    void repeatedAuthenticationFailuresAreUnhealthy() {
        var now = Instant.now();
        var metrics = new IntegrationMetrics("payroll-a", "1h", "Northstar", "Payroll", "employee_upsert",
                10, 3, 3, 30.0, 200, now.minusSeconds(30), now, now, List.of());

        var result = evaluator.evaluate(metrics, now);

        assertThat(result.status()).isEqualTo(HealthStatus.UNHEALTHY);
        assertThat(result.reasonCodes()).containsExactly("AUTH_FAILURES_REPEATED");
    }

    @Test
    void elevatedLatencyIsDegraded() {
        var now = Instant.now();
        var metrics = new IntegrationMetrics("esign-a", "1h", "Contoso", "E-signature", "send_document",
                25, 0, 0, 0.0, 1600, now, now, now, List.of());

        var result = evaluator.evaluate(metrics, now);

        assertThat(result.status()).isEqualTo(HealthStatus.DEGRADED);
        assertThat(result.reasonCodes()).containsExactly("LATENCY_ELEVATED");
    }

    @Test
    void providerOperationOverrideTakesPrecedenceOverGlobalThresholds() {
        var properties = new EvaluationProperties(Duration.ofMinutes(30), 5, 5.0, 15.0, 1500,
                Map.of("Payroll.employee_upsert", new EvaluationProperties.ThresholdOverride(
                        null, null, 25.0, 30.0, null)));
        var now = Instant.now();
        var metrics = new IntegrationMetrics("payroll-a", "1h", "Northstar", "Payroll", "employee_upsert",
                10, 2, 0, 20.0, 300, now, now, now, List.of());

        var result = new HealthEvaluator(properties).evaluate(metrics, now);

        assertThat(result.status()).isEqualTo(HealthStatus.HEALTHY);
    }
}