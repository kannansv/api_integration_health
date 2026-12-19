package pl.piomin.services.apiintegrationhealth.integration.command;

import java.time.Instant;
import java.util.List;

public record ExplanationResponse(String availability, String summary, List<String> likelyCauses,
                                  List<String> suggestedChecks, String advisory, String model,
                                  String schemaVersion, Instant generatedAt) {
    public ExplanationResponse {
        likelyCauses = List.copyOf(likelyCauses);
        suggestedChecks = List.copyOf(suggestedChecks);
    }

    public static ExplanationResponse unavailable(String availability) {
        return new ExplanationResponse(availability, null, List.of(), List.of(),
                "AI explanations are advisory and do not change health status or alerts.", null, "1", null);
    }
}