package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.piomin.services.apiintegrationhealth.eventstore.EventStore;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealth;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealthEvent;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class AppendExplanationHandler {
    private final EventStore eventStore;

        public AppendExplanationHandler(EventStore eventStore) {
        this.eventStore = eventStore;
    }

    @Transactional
    public CommandResult handle(String integrationId, UUID streamId, long expectedVersion,
                                GeneratedExplanation explanation, String model) {
        var history = eventStore.load(streamId);
        long currentVersion = history.stream().mapToLong(stored -> stored.version()).max().orElse(0);
        if (currentVersion != expectedVersion) {
            throw new OptimisticLockingFailureException("Integration changed while the explanation was generated");
        }
        IntegrationHealth aggregate = IntegrationHealth.replay(history.stream()
                .map(stored -> stored.event()).toList());
        var events = aggregate.explain(integrationId, explanation.summary(), explanation.likelyCauses(),
                explanation.suggestedChecks(), explanation.evidenceReferences(), model, Instant.now());
        long version = eventStore.append(streamId, expectedVersion, events,
                Map.of("command", "ExplainIntegrationCommand"));
        return new CommandResult(streamId, version);
    }
}