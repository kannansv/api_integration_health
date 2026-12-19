package pl.piomin.services.apiintegrationhealth.integration.command;

import java.util.Optional;

public interface ExplanationProvider {
    Optional<GeneratedExplanation> generate(AiEvidence evidence);

    String model();
}
