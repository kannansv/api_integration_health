package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import pl.piomin.services.apiintegrationhealth.eventstore.EventStore;
import pl.piomin.services.apiintegrationhealth.eventstore.IntegrationStreams;
import pl.piomin.services.apiintegrationhealth.config.TenantScope;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealth;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealthEvent;
import pl.piomin.services.apiintegrationhealth.integration.domain.DomainRuleException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class IngestEventsHandler {
    private final RequestMetricsRepository requestRepository;
    private final IntegrationStreams streams;
    private final EventStore eventStore;
    private final HealthEvaluator evaluator;

    public IngestEventsHandler(RequestMetricsRepository requestRepository, IntegrationStreams streams,
                               EventStore eventStore, HealthEvaluator evaluator) {
        this.requestRepository = requestRepository;
        this.streams = streams;
        this.eventStore = eventStore;
        this.evaluator = evaluator;
    }

    @Transactional
    public IngestResponse handle(IngestRequest request, TenantScope tenantScope) {
        int accepted = 0;
        int duplicates = 0;
        Set<String> changedIntegrations = new HashSet<>();
        Map<String, RequestEvent> identities = new HashMap<>();
        for (RequestEvent event : request.events()) {
            if (!tenantScope.permits(event.tenant())) {
                throw new AccessDeniedException("The token is not authorized for the requested tenant");
            }
            RequestEvent identity = identities.putIfAbsent(event.integrationId(), event);
            if (identity != null && (!identity.tenant().equals(event.tenant())
                    || !identity.provider().equals(event.provider())
                    || !identity.operation().equals(event.operation()))) {
                throw new DomainRuleException("An integration batch cannot mix tenant, provider or operation values");
            }
            if (requestRepository.insert(event)) {
                accepted++;
                changedIntegrations.add(event.integrationId());
            } else {
                duplicates++;
            }
        }

        for (String integrationId : changedIntegrations) {
            IntegrationMetrics identity = requestRepository.aggregate(integrationId, "1h");
            UUID streamId = streams.getOrCreate(integrationId, identity.tenant(), identity.provider(), identity.operation());
            var history = eventStore.load(streamId);
            List<IntegrationHealthEvent> recordedEvents = new ArrayList<>(history.stream()
                    .map(stored -> stored.event())
                    .toList());
            IntegrationHealth aggregate = IntegrationHealth.replay(recordedEvents);
            long expectedVersion = history.stream().mapToLong(stored -> stored.version()).max().orElse(0);
            List<IntegrationHealthEvent> newEvents = new ArrayList<>();
            for (String window : List.of("15m", "1h", "24h", "7d")) {
                IntegrationMetrics metrics = requestRepository.aggregate(integrationId, window);
                var snapshot = evaluator.evaluate(metrics, Instant.now());
                List<IntegrationHealthEvent> evaluationEvents = aggregate.evaluate(snapshot);
                newEvents.addAll(evaluationEvents);
                recordedEvents.addAll(evaluationEvents);
                aggregate = IntegrationHealth.replay(recordedEvents);
            }
            eventStore.append(streamId, expectedVersion, newEvents, Map.of("command", "IngestEventsCommand"));
        }
        return new IngestResponse(accepted, duplicates, changedIntegrations.size());
    }
}