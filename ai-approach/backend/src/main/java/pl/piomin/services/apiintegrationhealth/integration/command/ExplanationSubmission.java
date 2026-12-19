package pl.piomin.services.apiintegrationhealth.integration.command;

public record ExplanationSubmission(String availability, CommandResult commandResult,
                                    ExplanationResponse explanation) {
}