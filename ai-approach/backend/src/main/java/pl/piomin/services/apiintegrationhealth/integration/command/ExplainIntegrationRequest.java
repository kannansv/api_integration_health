package pl.piomin.services.apiintegrationhealth.integration.command;

import jakarta.validation.constraints.NotNull;

public record ExplainIntegrationRequest(@NotNull Long version) {
}