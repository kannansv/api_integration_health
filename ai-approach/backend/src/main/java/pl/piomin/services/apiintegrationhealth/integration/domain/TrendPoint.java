package pl.piomin.services.apiintegrationhealth.integration.domain;

public record TrendPoint(String time, double errors, long latency) {
}