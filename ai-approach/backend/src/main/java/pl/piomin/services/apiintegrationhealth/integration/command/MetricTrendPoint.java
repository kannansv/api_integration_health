package pl.piomin.services.apiintegrationhealth.integration.command;

public record MetricTrendPoint(String time, double errorRate, long p95Latency) {
}