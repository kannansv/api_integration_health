package pl.piomin.services.apiintegrationhealth.integration.domain;

public sealed interface IntegrationHealthEvent permits IntegrationEvaluated, AlertOpened, AlertResolved,
        ExplanationGenerated, FeedbackRecorded {
    String integrationId();
}
