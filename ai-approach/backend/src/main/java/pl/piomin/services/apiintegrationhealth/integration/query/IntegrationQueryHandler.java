package pl.piomin.services.apiintegrationhealth.integration.query;

import org.springframework.hateoas.PagedModel;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.piomin.services.apiintegrationhealth.integration.domain.HealthStatus;
import pl.piomin.services.apiintegrationhealth.integration.domain.TrendPoint;
import pl.piomin.services.apiintegrationhealth.integration.exception.IntegrationNotFoundException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class IntegrationQueryHandler {
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() { };
    private static final TypeReference<List<TrendPoint>> TREND_LIST = new TypeReference<>() { };

    private final JdbcClient jdbc;
    private final JsonMapper jsonMapper;

    public IntegrationQueryHandler(JdbcClient jdbc, JsonMapper jsonMapper) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
    }

    public PagedModel<IntegrationResponse> list(String status, String provider, String search, String window,
                                                 String tenantScope,
                                                 int page, int size, boolean editor) {
        String query = search == null || search.isBlank() ? null : "%" + escapeLike(search.trim()) + "%";
        String normalizedStatus = status == null || status.isBlank() ? null : HealthStatus.fromValue(status).value();
        String countSql = """
                SELECT COUNT(*) FROM query.integration_view
                                WHERE "window" = :window
                                    AND (CAST(:status AS text) IS NULL OR status = :status)
                  AND (CAST(:provider AS text) IS NULL OR provider = :provider)
                  AND (:tenantScope = '*' OR tenant = ANY(string_to_array(:tenantScope, ',')))
                  AND (CAST(:search AS text) IS NULL OR concat_ws(' ', id, tenant, provider, operation) ILIKE :search ESCAPE '!')
                """;
        long total = jdbc.sql(countSql)
                .param("status", normalizedStatus)
                .param("window", window)
                .param("provider", emptyToNull(provider))
                .param("tenantScope", tenantScope)
                .param("search", query)
                .query(Long.class)
                .single();

        List<IntegrationResponse> results = jdbc.sql("""
                        SELECT id, "window", version, tenant, provider, operation, status, reason, reason_codes::text AS reason_codes,
                               error_rate, request_volume, p95_latency, last_success, last_event, telemetry_received,
                               trend::text AS trend, ai_summary, ai_likely_causes::text AS ai_likely_causes,
                               ai_suggested_checks::text AS ai_suggested_checks, ai_generated_at, ai_model,
                               ai_evidence_references::text AS ai_evidence_references, last_feedback, active_alert
                        FROM query.integration_view
                                                WHERE "window" = :window
                                                    AND (CAST(:status AS text) IS NULL OR status = :status)
                          AND (CAST(:provider AS text) IS NULL OR provider = :provider)
                          AND (:tenantScope = '*' OR tenant = ANY(string_to_array(:tenantScope, ',')))
                          AND (CAST(:search AS text) IS NULL OR concat_ws(' ', id, tenant, provider, operation) ILIKE :search ESCAPE '!')
                        ORDER BY CASE status WHEN 'unhealthy' THEN 0 WHEN 'degraded' THEN 1 WHEN 'unknown' THEN 2 ELSE 3 END,
                                 updated_at DESC, tenant ASC
                        LIMIT :limit OFFSET :offset
                        """)
                .param("status", normalizedStatus)
                .param("window", window)
                .param("provider", emptyToNull(provider))
                .param("tenantScope", tenantScope)
                .param("search", query)
                .param("limit", size)
                .param("offset", (long) page * size)
                .query((resultSet, rowNumber) -> response(resultSet, editor))
                .list();
        long pages = total == 0 ? 0 : (total + size - 1) / size;
        return PagedModel.of(results, new PagedModel.PageMetadata(size, page, total, pages));
    }

    public IntegrationResponse get(String integrationId, String window, String tenantScope, boolean editor) {
        return jdbc.sql("""
                        SELECT id, "window", version, tenant, provider, operation, status, reason, reason_codes::text AS reason_codes,
                               error_rate, request_volume, p95_latency, last_success, last_event, telemetry_received,
                               trend::text AS trend, ai_summary, ai_likely_causes::text AS ai_likely_causes,
                               ai_suggested_checks::text AS ai_suggested_checks, ai_generated_at, ai_model,
                               ai_evidence_references::text AS ai_evidence_references, last_feedback, active_alert
                                                FROM query.integration_view WHERE id = :id AND "window" = :window
                                                    AND (:tenantScope = '*' OR tenant = ANY(string_to_array(:tenantScope, ',')))
                        """)
                .param("id", integrationId)
                .param("window", window)
                .param("tenantScope", tenantScope)
                .query((resultSet, rowNumber) -> response(resultSet, editor))
                .optional()
                .orElseThrow(() -> new IntegrationNotFoundException(integrationId));
    }

        public PagedModel<HealthHistoryResponse> history(String integrationId, String window, String tenantScope,
                                                                                                            int page, int size) {
                get(integrationId, window, tenantScope, false);
                long total = jdbc.sql("""
                                                SELECT COUNT(*) FROM query.health_history h
                                                JOIN query.integration_view v ON v.id = h.integration_id AND v."window" = h."window"
                                                WHERE h.integration_id = :id AND h."window" = :window
                                                    AND (:tenantScope = '*' OR v.tenant = ANY(string_to_array(:tenantScope, ',')))
                                                """)
                                .param("id", integrationId).param("window", window).param("tenantScope", tenantScope)
                                .query(Long.class).single();
        List<HealthHistoryResponse> results = jdbc.sql("""
                SELECT stream_version, "window", status, reason, reason_codes::text AS reason_codes, error_rate,
                               request_volume, p95_latency, last_success, last_event, telemetry_received, occurred_at
                                FROM query.health_history h JOIN query.integration_view v
                                        ON v.id = h.integration_id AND v."window" = h."window"
                                WHERE h.integration_id = :id AND h."window" = :window
                                    AND (:tenantScope = '*' OR v.tenant = ANY(string_to_array(:tenantScope, ',')))
                        ORDER BY global_seq DESC LIMIT :limit OFFSET :offset
                        """)
                .param("id", integrationId)
                .param("window", window)
                .param("tenantScope", tenantScope)
                .param("limit", size)
                .param("offset", (long) page * size)
                .query(this::historyRow)
                .list();
        long pages = total == 0 ? 0 : (total + size - 1) / size;
        return PagedModel.of(results, new PagedModel.PageMetadata(size, page, total, pages));
    }

    private IntegrationResponse response(ResultSet resultSet, boolean editor) throws SQLException {
        HealthStatus status = HealthStatus.fromValue(resultSet.getString("status"));
        String summary = resultSet.getString("ai_summary");
        IntegrationResponse.Explanation explanation = summary == null ? null : new IntegrationResponse.Explanation(
                summary, readList(resultSet.getString("ai_likely_causes"), STRING_LIST),
                readList(resultSet.getString("ai_suggested_checks"), STRING_LIST),
                readList(resultSet.getString("ai_evidence_references"), STRING_LIST), instant(resultSet, "ai_generated_at"),
                resultSet.getString("ai_model"), resultSet.getString("last_feedback"));
        List<String> actions = editor && "1h".equals(resultSet.getString("window"))
            && (status == HealthStatus.DEGRADED || status == HealthStatus.UNHEALTHY)
                ? List.of("explanation", "feedback") : List.of();
        return new IntegrationResponse(resultSet.getString("id"), resultSet.getString("window"), resultSet.getLong("version"),
                resultSet.getString("tenant"), resultSet.getString("provider"), resultSet.getString("operation"),
                status, resultSet.getString("reason"), readList(resultSet.getString("reason_codes"), STRING_LIST),
                resultSet.getDouble("error_rate"), resultSet.getLong("request_volume"),
                resultSet.getLong("p95_latency"), instant(resultSet, "last_success"),
                instant(resultSet, "last_event"), instant(resultSet, "telemetry_received"),
                readList(resultSet.getString("trend"), TREND_LIST), explanation,
                resultSet.getBoolean("active_alert"), actions);
    }

    private HealthHistoryResponse historyRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new HealthHistoryResponse(resultSet.getLong("stream_version"), resultSet.getString("window"),
                HealthStatus.fromValue(resultSet.getString("status")), resultSet.getString("reason"),
                readList(resultSet.getString("reason_codes"), STRING_LIST), resultSet.getDouble("error_rate"),
                resultSet.getLong("request_volume"), resultSet.getLong("p95_latency"),
                instant(resultSet, "last_success"), instant(resultSet, "last_event"),
                instant(resultSet, "telemetry_received"), instant(resultSet, "occurred_at"));
    }

    private <T> List<T> readList(String json, TypeReference<List<T>> type) {
        if (json == null) {
            return List.of();
        }
        try {
            return jsonMapper.readValue(json, type);
        } catch (Exception exception) {
            throw new IllegalStateException("Invalid JSON in integration read model", exception);
        }
    }

    private static Instant instant(ResultSet resultSet, String column) throws SQLException {
        var timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() || "all".equalsIgnoreCase(value) ? null : value;
    }

    private static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}