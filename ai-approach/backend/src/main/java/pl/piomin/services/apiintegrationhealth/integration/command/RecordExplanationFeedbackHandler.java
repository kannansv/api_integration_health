package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.piomin.services.apiintegrationhealth.config.TenantScope;
import pl.piomin.services.apiintegrationhealth.eventstore.EventStore;
import pl.piomin.services.apiintegrationhealth.eventstore.IntegrationStreams;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealth;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationEvaluated;
import pl.piomin.services.apiintegrationhealth.integration.exception.IntegrationNotFoundException;

import java.time.Instant;
import java.util.Map;

@Service
public class RecordExplanationFeedbackHandler {
    private final IntegrationStreams streams;
    private final EventStore eventStore;
    private final FeedbackCorrectionRepository corrections;

    public RecordExplanationFeedbackHandler(IntegrationStreams streams,
                                            EventStore eventStore, FeedbackCorrectionRepository corrections) {
        this.streams = streams;
        this.eventStore = eventStore;
        this.corrections = corrections;
    }

    @Transactional
    public CommandResult handle(String integrationId, ExplanationFeedbackRequest request, TenantScope tenantScope) {
        var streamId = streams.find(integrationId)
                .orElseThrow(() -> new IntegrationNotFoundException(integrationId));
        var history = eventStore.load(streamId);
        long currentVersion = history.stream().mapToLong(stored -> stored.version()).max().orElse(0);
        if (request.version() != currentVersion) {
            throw new OptimisticLockingFailureException("Integration view is stale; reload before submitting feedback");
        }
        IntegrationEvaluated evaluation = history.stream().map(stored -> stored.event())
                .filter(IntegrationEvaluated.class::isInstance)
                .map(IntegrationEvaluated.class::cast)
                .filter(event -> event.window().equals("1h"))
                .reduce((first, latest) -> latest)
                .orElseThrow(() -> new IntegrationNotFoundException(integrationId));
        if (!tenantScope.permits(evaluation.tenant())) {
            throw new AccessDeniedException("The token is not authorized for the requested tenant");
        }
        var aggregate = IntegrationHealth.replay(history.stream().map(stored -> stored.event()).toList());
        Instant submittedAt = Instant.now();
        var event = aggregate.recordFeedback(integrationId, request.feedback(), submittedAt);
        long version = eventStore.append(streamId, currentVersion, event,
                Map.of("command", "RecordExplanationFeedbackCommand"));
        if (request.correction() != null && !request.correction().isBlank()) {
            corrections.store(integrationId, submittedAt, request.correction());
        }
        return new CommandResult(streamId, version);
    }
}