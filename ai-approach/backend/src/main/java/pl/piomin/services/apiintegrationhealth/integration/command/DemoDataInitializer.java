package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import pl.piomin.services.apiintegrationhealth.config.TenantScope;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {
    private final IngestEventsHandler ingestion;

    public DemoDataInitializer(IngestEventsHandler ingestion) {
        this.ingestion = ingestion;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = Instant.now();
        List<RequestEvent> events = new ArrayList<>();
        add(events, "payroll-northstar", "Northstar Labs", "Payroll", "employee_upsert", now,
                10, 4, "authentication", 620);
        add(events, "esign-contoso", "Contoso Health", "E-signature", "send_document", now,
                10, 1, "provider_5xx", 1650);
        add(events, "ats-acme", "Acme Manufacturing", "ATS", "candidate_sync", now,
                12, 0, "unknown", 320);
        add(events, "directory-fabrikam", "Fabrikam Inc.", "Directory Sync", "user_directory", now,
                2, 0, "unknown", 260);
        ingestion.handle(new IngestRequest(events), new TenantScope(Set.of(), true, true));
    }

    private static void add(List<RequestEvent> target, String integrationId, String tenant, String provider,
                            String operation, Instant now, int count, int failures, String errorCategory,
                            long latencyMs) {
        for (int index = 0; index < count; index++) {
            boolean failed = index < failures;
            target.add(new RequestEvent(UUID.randomUUID().toString(), integrationId, tenant, provider, operation,
                    now.minusSeconds(index * 30L), failed ? ("authentication".equals(errorCategory) ? 401 : 503) : 200,
                    failed ? "failure" : "success", failed ? errorCategory : "unknown", latencyMs + index * 7L));
        }
    }
}
