package pl.piomin.services.apiintegrationhealth.integration.command;

import java.util.List;

public record GeneratedExplanation(String summary, List<String> likelyCauses, List<String> suggestedChecks,
                                   List<String> evidenceReferences) {
    public GeneratedExplanation {
        likelyCauses = List.copyOf(likelyCauses);
        suggestedChecks = List.copyOf(suggestedChecks);
        evidenceReferences = List.copyOf(evidenceReferences);
    }
}
