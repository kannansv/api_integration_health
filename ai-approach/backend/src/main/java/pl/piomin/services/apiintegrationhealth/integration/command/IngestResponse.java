package pl.piomin.services.apiintegrationhealth.integration.command;

public record IngestResponse(int accepted, int duplicates, int evaluationsQueued) {
}