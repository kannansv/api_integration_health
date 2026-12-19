package pl.piomin.services.apiintegrationhealth.integration.query;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.hateoas.PagedModel;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.piomin.services.apiintegrationhealth.config.TenantScope;

@RestController
@RequestMapping("/api/health-integrations")
@Tag(name = "Integration Health")
@SecurityRequirement(name = "bearer")
@Validated
public class IntegrationQueryController {
    private final IntegrationQueryHandler handler;

    public IntegrationQueryController(IntegrationQueryHandler handler) {
        this.handler = handler;
    }

    @GetMapping
    @Operation(operationId = "listHealthIntegrations")
    public PagedModel<IntegrationResponse> listHealthIntegrations(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String provider,
            @RequestParam(name = "q", required = false) String search,
            @RequestParam(required = false, defaultValue = "1h") String window,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size,
            Authentication authentication) {
        TenantScope scope = TenantScope.from(authentication);
        return handler.list(status, provider, search, normalizeWindow(window), scope.queryParameter(),
            page, size, scope.editor());
    }

    @GetMapping("/{integrationId}")
    @Operation(operationId = "getHealthIntegration")
    public IntegrationResponse getHealthIntegration(@PathVariable String integrationId,
                                                     @RequestParam(required = false, defaultValue = "1h") String window,
                                                     Authentication authentication) {
        TenantScope scope = TenantScope.from(authentication);
        return handler.get(integrationId, normalizeWindow(window), scope.queryParameter(), scope.editor());
    }

    @GetMapping("/{integrationId}/history")
    @Operation(operationId = "listHealthHistory")
    public PagedModel<HealthHistoryResponse> listHealthHistory(
            @PathVariable String integrationId,
            @RequestParam(required = false, defaultValue = "1h") String window,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size,
            Authentication authentication) {
        TenantScope scope = TenantScope.from(authentication);
        return handler.history(integrationId, normalizeWindow(window), scope.queryParameter(), page, size);
    }

    private static String normalizeWindow(String window) {
        return switch (window.toLowerCase(java.util.Locale.ROOT)) {
            case "15m", "15 minutes" -> "15m";
            case "1h", "1 hour" -> "1h";
            case "24h", "24 hours" -> "24h";
            case "7d", "7 days" -> "7d";
            default -> throw new IllegalArgumentException("window must be one of 15m, 1h, 24h or 7d");
        };
    }
}