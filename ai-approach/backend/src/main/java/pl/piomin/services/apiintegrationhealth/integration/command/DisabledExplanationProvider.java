package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.ai.enabled", havingValue = "false", matchIfMissing = true)
public class DisabledExplanationProvider implements ExplanationProvider {
    @Override
    public Optional<GeneratedExplanation> generate(AiEvidence evidence) {
        return Optional.empty();
    }

    @Override
    public String model() {
        return "disabled";
    }
}
