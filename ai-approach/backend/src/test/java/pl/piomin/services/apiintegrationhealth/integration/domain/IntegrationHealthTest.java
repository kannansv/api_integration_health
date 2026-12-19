package pl.piomin.services.apiintegrationhealth.integration.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IntegrationHealthTest {
    @Test
    void opensAlertForUnhealthyAndResolvesWhenHealthy() {
        var now = Instant.now();
        var unhealthy = new HealthSnapshot("payroll-a", "1h", "Northstar", "Payroll", "employee_upsert",
                HealthStatus.UNHEALTHY, "Repeated authentication failures", List.of("AUTH_FAILURES_REPEATED"),
                20.0, 20, 600, now.minusSeconds(60), now, now, List.of(), now);
        List<IntegrationHealthEvent> openEvents = IntegrationHealth.replay(List.of()).evaluate(unhealthy);
        assertThat(openEvents).hasSize(2);
        assertThat(openEvents.get(1)).isInstanceOf(AlertOpened.class);

        var healthy = new HealthSnapshot("payroll-a", "1h", "Northstar", "Payroll", "employee_upsert",
                HealthStatus.HEALTHY, "Within thresholds", List.of("WITHIN_CONFIGURED_LIMITS"),
                0.0, 20, 300, now, now, now, List.of(), now);
        List<IntegrationHealthEvent> resolveEvents = IntegrationHealth.replay(openEvents).evaluate(healthy);
        assertThat(resolveEvents).hasSize(2);
        assertThat(resolveEvents.getLast()).isInstanceOf(AlertResolved.class);
    }
}