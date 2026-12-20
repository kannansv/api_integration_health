package pl.piomin.services.apiintegrationhealth.integration.projection;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import pl.piomin.services.apiintegrationhealth.eventstore.StoredEvent;
import pl.piomin.services.apiintegrationhealth.integration.domain.AlertOpened;
import pl.piomin.services.apiintegrationhealth.integration.domain.AlertResolved;
import pl.piomin.services.apiintegrationhealth.integration.domain.ExplanationGenerated;
import pl.piomin.services.apiintegrationhealth.integration.domain.FeedbackRecorded;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationEvaluated;

import java.sql.Timestamp;
import java.time.Instant;

@Component
public class IntegrationProjection {
    private static final String NAME = "integration-health";

    private final Subscriptions subscriptions;
    private final JdbcClient jdbc;
    private final JsonMapper jsonMapper;

    public IntegrationProjection(Subscriptions subscriptions, JdbcClient jdbc, JsonMapper jsonMapper) {
        this.subscriptions = subscriptions;
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
    }

    @Scheduled(fixedDelayString = "${app.projection.delay:PT0.5S}")
    public void project() {
        subscriptions.poll(NAME, this::apply);
    }

    @Transactional
    public void rebuild() {
        jdbc.sql("DELETE FROM query.health_history").update();
        jdbc.sql("DELETE FROM query.integration_view").update();
        subscriptions.reset(NAME);
    }

    private void apply(StoredEvent stored) {
        switch (stored.event()) {
            case IntegrationEvaluated event -> applyEvaluation(stored, event);
            case AlertOpened event -> applyAlertOpened(event);
            case AlertResolved event -> applyAlertResolved(event);
            case ExplanationGenerated event -> applyExplanation(event);
            case FeedbackRecorded event -> applyFeedback(event);
        }
        jdbc.sql("UPDATE query.integration_view SET version = :version WHERE id = :id AND version < :version")
                .param("version", stored.version())
                .param("id", stored.event().integrationId())
                .update();
    }

    private void applyEvaluation(StoredEvent stored, IntegrationEvaluated event) {
        var streamId = stored.streamId();
        jdbc.sql("""
                        INSERT INTO query.integration_view
                            (id, "window", stream_id, tenant, provider, operation, status, reason, reason_codes, error_rate,
                             request_volume, p95_latency, last_success, last_event, telemetry_received, trend,
                             version, updated_at)
                        VALUES
                            (:id, :window, :streamId, :tenant, :provider, :operation, :status, :reason,
                             CAST(:reasonCodes AS jsonb), :errorRate, :requestVolume, :p95Latency,
                             :lastSuccess, :lastEvent, :telemetryReceived, CAST(:trend AS jsonb), :version, :updatedAt)
                        ON CONFLICT (id, "window") DO UPDATE SET
                            stream_id = EXCLUDED.stream_id, tenant = EXCLUDED.tenant, provider = EXCLUDED.provider,
                            operation = EXCLUDED.operation, status = EXCLUDED.status, reason = EXCLUDED.reason,
                            reason_codes = EXCLUDED.reason_codes, error_rate = EXCLUDED.error_rate,
                            request_volume = EXCLUDED.request_volume, p95_latency = EXCLUDED.p95_latency,
                            last_success = EXCLUDED.last_success, last_event = EXCLUDED.last_event,
                            telemetry_received = EXCLUDED.telemetry_received, trend = EXCLUDED.trend,
                            version = EXCLUDED.version, updated_at = EXCLUDED.updated_at
                        WHERE query.integration_view.version < EXCLUDED.version
                        """)
                .param("id", event.integrationId())
                    .param("window", event.window())
                .param("streamId", streamId)
                .param("tenant", event.tenant())
                .param("provider", event.provider())
                .param("operation", event.operation())
                .param("status", event.status().value())
                .param("reason", event.reason())
                .param("reasonCodes", json(event.reasonCodes()))
                .param("errorRate", event.errorRate())
                .param("requestVolume", event.requestVolume())
                .param("p95Latency", event.p95Latency())
                .param("lastSuccess", timestamp(event.lastSuccess()))
                .param("lastEvent", timestamp(event.lastEvent()))
                .param("telemetryReceived", timestamp(event.telemetryReceived()))
                .param("trend", json(event.trend()))
                .param("version", stored.version())
                .param("updatedAt", Timestamp.from(stored.occurredAt()))
                .update();

        jdbc.sql("""
                        INSERT INTO query.health_history
                            (global_seq, integration_id, "window", stream_version, status, reason, reason_codes, error_rate,
                             request_volume, p95_latency, last_success, last_event, telemetry_received, trend, occurred_at)
                        VALUES (:globalSeq, :id, :window, :version, :status, :reason, CAST(:reasonCodes AS jsonb), :errorRate,
                                :requestVolume, :p95Latency, :lastSuccess, :lastEvent, :telemetryReceived,
                                CAST(:trend AS jsonb), :occurredAt)
                        ON CONFLICT (global_seq) DO NOTHING
                        """)
                .param("globalSeq", stored.globalSeq())
                .param("id", event.integrationId())
                .param("window", event.window())
                .param("version", stored.version())
                .param("status", event.status().value())
                .param("reason", event.reason())
                .param("reasonCodes", json(event.reasonCodes()))
                .param("errorRate", event.errorRate())
                .param("requestVolume", event.requestVolume())
                .param("p95Latency", event.p95Latency())
                .param("lastSuccess", timestamp(event.lastSuccess()))
                .param("lastEvent", timestamp(event.lastEvent()))
                .param("telemetryReceived", timestamp(event.telemetryReceived()))
                .param("trend", json(event.trend()))
                .param("occurredAt", Timestamp.from(stored.occurredAt()))
                .update();
    }

    private void applyAlertOpened(AlertOpened event) {
        jdbc.sql("""
                        UPDATE query.integration_view
                        SET active_alert = TRUE, alert_severity = :severity
                        WHERE id = :id
                        """)
                .param("severity", event.severity().value())
                .param("id", event.integrationId())
                .update();
    }

    private void applyAlertResolved(AlertResolved event) {
        jdbc.sql("""
                        UPDATE query.integration_view SET active_alert = FALSE, alert_severity = NULL
                        WHERE id = :id
                        """)
                .param("id", event.integrationId())
                .update();
    }

    private void applyExplanation(ExplanationGenerated event) {
        jdbc.sql("""
                        UPDATE query.integration_view
                        SET ai_summary = :summary, ai_likely_causes = CAST(:causes AS jsonb),
                            ai_suggested_checks = CAST(:checks AS jsonb),
                            ai_evidence_references = CAST(:evidence AS jsonb),
                            ai_generated_at = :generatedAt, ai_model = :model
                        WHERE id = :id AND "window" = '1h'
                        """)
                .param("summary", event.summary())
                .param("causes", json(event.likelyCauses()))
                .param("checks", json(event.suggestedChecks()))
                .param("evidence", json(event.evidenceReferences()))
                .param("generatedAt", Timestamp.from(event.generatedAt()))
                .param("model", event.model())
                .param("id", event.integrationId())
                .update();
    }

    private void applyFeedback(FeedbackRecorded event) {
        jdbc.sql("UPDATE query.integration_view SET last_feedback = :feedback WHERE id = :id AND \"window\" = '1h'")
                .param("feedback", event.feedback())
                .param("id", event.integrationId())
                .update();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private String json(Object value) {
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not serialize projection data", exception);
        }
    }
}