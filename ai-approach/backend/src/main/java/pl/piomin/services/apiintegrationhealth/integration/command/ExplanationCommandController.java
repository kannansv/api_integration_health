package pl.piomin.services.apiintegrationhealth.integration.command;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.piomin.services.apiintegrationhealth.config.TenantScope;

@RestController
@RequestMapping("/api/health-integrations/{integrationId}")
@Tag(name = "Integration Health")
@SecurityRequirement(name = "bearer")
public class ExplanationCommandController {
    private final ExplainIntegrationHandler explainHandler;
    private final RecordExplanationFeedbackHandler feedbackHandler;

    public ExplanationCommandController(ExplainIntegrationHandler explainHandler,
                                        RecordExplanationFeedbackHandler feedbackHandler) {
        this.explainHandler = explainHandler;
        this.feedbackHandler = feedbackHandler;
    }

    @PostMapping("/explanation")
    @Operation(operationId = "explainHealthIntegration")
    public ResponseEntity<?> explainHealthIntegration(@PathVariable String integrationId,
                                                       @Valid @RequestBody ExplainIntegrationRequest request,
                                                       Authentication authentication) {
        ExplanationSubmission submission = explainHandler.handle(integrationId, request, TenantScope.from(authentication));
        if (submission.commandResult() != null) {
            return ResponseEntity.accepted().body(submission.commandResult());
        }
        return ResponseEntity.status(submission.availability().equals("disabled")
                ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(submission.explanation());
    }

    @PostMapping("/feedback")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(operationId = "recordExplanationFeedback")
    public CommandResult recordExplanationFeedback(@PathVariable String integrationId,
                                                     @Valid @RequestBody ExplanationFeedbackRequest request,
                                                     Authentication authentication) {
        return feedbackHandler.handle(integrationId, request, TenantScope.from(authentication));
    }
}