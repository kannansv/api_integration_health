package pl.piomin.services.apiintegrationhealth.integration.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record RequestEvent(
        @NotBlank @Size(max = 160) String eventId,
        @NotBlank @Size(max = 120) String integrationId,
        @NotBlank @Size(max = 160) String tenant,
        @NotBlank @Size(max = 100) String provider,
        @NotBlank @Size(max = 120) String operation,
        @NotNull @PastOrPresent Instant timestamp,
        @Min(100) @Max(599) Integer httpStatus,
        @NotBlank @Pattern(regexp = "success|failure|timeout|unknown") String outcome,
        @NotBlank @Size(max = 64) @Pattern(regexp = "authentication|authorization|rate_limited|provider_5xx|network_timeout|connection|validation|configuration|unknown") String errorCategory,
        @PositiveOrZero Long latencyMs) {
}