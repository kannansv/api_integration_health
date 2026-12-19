package pl.piomin.services.apiintegrationhealth.integration.exception;

public final class IntegrationNotFoundException extends RuntimeException {
    public IntegrationNotFoundException(String integrationId) {
        super("Integration " + integrationId + " was not found");
    }
}
