package pl.piomin.services.apiintegrationhealth.integration.command;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.ai.enabled", havingValue = "true")
public class OpenAiExplanationProvider implements ExplanationProvider {
    private static final Logger logger = LoggerFactory.getLogger(OpenAiExplanationProvider.class);
    private static final String SYSTEM_PROMPT = """
            You explain deterministic API integration health evidence to operations staff.
            You are advisory only: never claim to change health status, thresholds, or alerts and never recommend
            automated actions. Use only the supplied metrics and reason codes. Do not invent causes or facts.
            Return a short summary, plausible causes with uncertainty, suggested read-only investigation checks,
            and evidenceReferences copied exactly from the supplied allowedEvidenceReferences list.
            Do not include tenant names, identifiers, secrets, or personal data.
            """;

    private final ChatClient chatClient;
    private final AiProperties properties;

    public OpenAiExplanationProvider(ChatClient.Builder builder, AiProperties properties) {
        this.chatClient = builder.defaultSystem(SYSTEM_PROMPT).build();
        this.properties = properties;
    }

    @Override
    public Optional<GeneratedExplanation> generate(AiEvidence evidence) {
        String userPrompt = """
                Produce an advisory health explanation for metric window 1h.
                Deterministic status: %s
                Reason codes: %s
                Error rate: %.1f%%
                Request volume: %d
                p95 latency: %d ms
                Allowed evidence references (copy exact values only): %s
                """.formatted(evidence.status().value(), evidence.reasonCodes(), evidence.errorRate(),
                evidence.requestVolume(), evidence.p95Latency(), allowedEvidence(evidence));
        try {
            GeneratedExplanation result = chatClient.prompt()
                    .user(userPrompt)
                    .call()
                    .entity(GeneratedExplanation.class, format -> format.useProviderStructuredOutput().validateSchema());
            return Optional.ofNullable(result);
        } catch (RuntimeException exception) {
            logger.warn("AI explanation provider failed: {}", exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    @Override
    public String model() {
        return properties.model();
    }

    private static String allowedEvidence(AiEvidence evidence) {
        return "[" + String.join(", ", evidence.reasonCodes()) + ", errorRate="
                + String.format(java.util.Locale.ROOT, "%.1f%%", evidence.errorRate()) + ", requestVolume="
                + evidence.requestVolume() + ", p95Latency=" + evidence.p95Latency() + "ms, window=1h]";
    }
}
