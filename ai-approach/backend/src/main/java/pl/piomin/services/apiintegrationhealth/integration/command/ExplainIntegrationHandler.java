package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import pl.piomin.services.apiintegrationhealth.config.TenantScope;
import pl.piomin.services.apiintegrationhealth.eventstore.EventStore;
import pl.piomin.services.apiintegrationhealth.eventstore.IntegrationStreams;
import pl.piomin.services.apiintegrationhealth.integration.domain.DomainRuleException;
import pl.piomin.services.apiintegrationhealth.integration.domain.HealthStatus;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationEvaluated;
import pl.piomin.services.apiintegrationhealth.integration.exception.IntegrationNotFoundException;

import java.util.HashSet;
import java.util.Set;

@Service
public class ExplainIntegrationHandler {
    private final AiProperties properties;
    private final ExplanationProvider provider;
    private final EventStore eventStore;
    private final IntegrationStreams streams;
    private final AppendExplanationHandler appendHandler;

    public ExplainIntegrationHandler(AiProperties properties, ExplanationProvider provider,
                                     EventStore eventStore, IntegrationStreams streams,
                                     AppendExplanationHandler appendHandler) {
        this.properties = properties;
        this.provider = provider;
        this.eventStore = eventStore;
        this.streams = streams;
        this.appendHandler = appendHandler;
    }

    public ExplanationSubmission handle(String integrationId, ExplainIntegrationRequest request, TenantScope tenantScope) {
        if (!properties.enabled()) {
            return new ExplanationSubmission("disabled", null, ExplanationResponse.unavailable("disabled"));
        }
        var streamId = streams.find(integrationId)
            .orElseThrow(() -> new IntegrationNotFoundException(integrationId));
        var history = eventStore.load(streamId);
        long currentVersion = history.stream().mapToLong(stored -> stored.version()).max().orElse(0);
        if (request.version() != currentVersion) {
            throw new OptimisticLockingFailureException(
                "Integration view is stale; reload before requesting an explanation");
        }
        IntegrationEvaluated evaluation = history.stream()
            .map(stored -> stored.event())
            .filter(IntegrationEvaluated.class::isInstance)
            .map(IntegrationEvaluated.class::cast)
            .filter(event -> event.window().equals("1h"))
            .reduce((first, latest) -> latest)
            .orElseThrow(() -> new IntegrationNotFoundException(integrationId));
        if (!tenantScope.permits(evaluation.tenant())) {
            throw new AccessDeniedException("The token is not authorized for the requested tenant");
        }
        if (evaluation.status() != HealthStatus.DEGRADED && evaluation.status() != HealthStatus.UNHEALTHY) {
            throw new DomainRuleException("Explanations are only available for degraded or unhealthy integrations");
        }
        AiEvidence evidence = new AiEvidence(evaluation.status(), evaluation.reasonCodes(), evaluation.errorRate(),
            evaluation.requestVolume(), evaluation.p95Latency(), evaluation.window());
        var generated = provider.generate(evidence);
        if (generated.isEmpty() || !validEvidence(generated.get(), evidence)) {
            return new ExplanationSubmission("unavailable", null,
                    ExplanationResponse.unavailable("unavailable"));
        }

        GeneratedExplanation explanation = generated.get();
        CommandResult commandResult = appendHandler.handle(integrationId, streamId, request.version(), explanation,
                provider.model());
        return new ExplanationSubmission("accepted", commandResult, null);
    }

    private static boolean validEvidence(GeneratedExplanation result, AiEvidence evidence) {
        if (result.summary() == null || result.summary().isBlank() || result.summary().length() > 1200
                || result.likelyCauses().size() > 5 || result.suggestedChecks().size() > 8
                || result.evidenceReferences().isEmpty()) {
            return false;
        }
        Set<String> allowed = new HashSet<>(evidence.reasonCodes());
        allowed.add("errorRate=" + String.format(java.util.Locale.ROOT, "%.1f%%", evidence.errorRate()));
        allowed.add("requestVolume=" + evidence.requestVolume());
        allowed.add("p95Latency=" + evidence.p95Latency() + "ms");
        allowed.add("window=1h");
        Set<String> required = Set.of("errorRate=" + String.format(java.util.Locale.ROOT, "%.1f%%", evidence.errorRate()),
            "requestVolume=" + evidence.requestVolume(), "p95Latency=" + evidence.p95Latency() + "ms", "window=1h");
        return allowed.containsAll(result.evidenceReferences()) && result.evidenceReferences().containsAll(required);
    }
}