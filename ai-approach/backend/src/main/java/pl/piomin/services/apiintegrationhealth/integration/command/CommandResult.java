package pl.piomin.services.apiintegrationhealth.integration.command;

import java.util.UUID;

public record CommandResult(UUID id, long version) {
}