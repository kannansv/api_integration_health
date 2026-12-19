package pl.piomin.services.apiintegrationhealth.integration.domain;

import java.time.Instant;
import java.util.List;

public record ExplanationGenerated(String integrationId, String summary, List<String> likelyCauses,
                                  List<String> suggestedChecks, List<String> evidenceReferences,
                                  String model, Instant generatedAt)
        implements IntegrationHealthEvent {
    public ExplanationGenerated {
        likelyCauses = List.copyOf(likelyCauses);
        suggestedChecks = List.copyOf(suggestedChecks);
        evidenceReferences = List.copyOf(evidenceReferences);
    }
}