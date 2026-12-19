package pl.piomin.services.apiintegrationhealth.integration.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ExplanationFeedbackRequest(@NotBlank @Pattern(regexp = "useful|not-useful") String feedback,
										@Size(max = 2000) String correction, @NotNull Long version) {
}