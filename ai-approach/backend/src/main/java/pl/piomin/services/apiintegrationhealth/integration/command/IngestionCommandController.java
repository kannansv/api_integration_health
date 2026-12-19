package pl.piomin.services.apiintegrationhealth.integration.command;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.piomin.services.apiintegrationhealth.config.TenantScope;

@RestController
@RequestMapping("/api/ingest")
@Tag(name = "Event Ingestion")
@SecurityRequirement(name = "bearer")
public class IngestionCommandController {
    private final IngestEventsHandler handler;

    public IngestionCommandController(IngestEventsHandler handler) {
        this.handler = handler;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(operationId = "ingestEvents", description = "The health read model is updated asynchronously from the event store.")
    public IngestResponse ingestEvents(@Valid @RequestBody IngestRequest request, Authentication authentication) {
        return handler.handle(request, TenantScope.from(authentication));
    }
}