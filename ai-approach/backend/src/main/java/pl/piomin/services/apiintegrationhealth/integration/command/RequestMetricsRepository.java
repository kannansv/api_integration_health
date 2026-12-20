package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class RequestMetricsRepository {
    private final JdbcClient jdbc;

    public RequestMetricsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean insert(RequestEvent event) {
        return jdbc.sql("""
                        INSERT INTO command.request_events
                            (event_id, integration_id, tenant, provider, operation, occurred_at, http_status,
                             outcome, error_category, latency_ms)
                        VALUES
                            (:eventId, :integrationId, :tenant, :provider, :operation, :timestamp, :httpStatus,
                             :outcome, :errorCategory, :latencyMs)
                        ON CONFLICT (event_id) DO NOTHING
                        """)
                .param("eventId", event.eventId())
                .param("integrationId", event.integrationId())
                .param("tenant", event.tenant())
                .param("provider", event.provider())
                .param("operation", event.operation())
                .param("timestamp", Timestamp.from(event.timestamp()))
                .param("httpStatus", event.httpStatus())
                .param("outcome", event.outcome())
                .param("errorCategory", event.errorCategory())
                .param("latencyMs", event.latencyMs())
                .update() == 1;
    }

    public IntegrationMetrics aggregate(String integrationId, String window) {
        WindowSpec spec = WindowSpec.forKey(window);
        IntegrationMetrics snapshot = jdbc.sql("""
                        SELECT integration_id,
                               (array_agg(tenant ORDER BY occurred_at DESC))[1] AS tenant,
                               (array_agg(provider ORDER BY occurred_at DESC))[1] AS provider,
                               (array_agg(operation ORDER BY occurred_at DESC))[1] AS operation,
                               COUNT(*) FILTER (WHERE occurred_at >= now() - make_interval(secs => :windowSeconds)) AS request_volume,
                               COUNT(*) FILTER (WHERE occurred_at >= now() - make_interval(secs => :windowSeconds)
                                                AND outcome <> 'success') AS failure_count,
                               COUNT(*) FILTER (WHERE occurred_at >= now() - make_interval(secs => :windowSeconds)
                                                AND error_category IN ('authentication', 'authorization')) AS auth_failures,
                               COALESCE(100.0 * COUNT(*) FILTER (WHERE occurred_at >= now() - make_interval(secs => :windowSeconds)
                                                AND outcome <> 'success') /
                                        NULLIF(COUNT(*) FILTER (WHERE occurred_at >= now() - make_interval(secs => :windowSeconds)), 0), 0) AS error_rate,
                               COALESCE(percentile_disc(0.95) WITHIN GROUP (ORDER BY latency_ms)
                                        FILTER (WHERE occurred_at >= now() - make_interval(secs => :windowSeconds)), 0) AS p95_latency,
                               MAX(occurred_at) FILTER (WHERE outcome = 'success') AS last_success,
                               MAX(occurred_at) AS last_event,
                               MAX(ingested_at) AS telemetry_received
                        FROM command.request_events
                        WHERE integration_id = :integrationId
                        GROUP BY integration_id
                        """)
                .param("integrationId", integrationId)
                .param("windowSeconds", spec.windowSeconds())
                .query((resultSet, rowNumber) -> new IntegrationMetrics(
                        resultSet.getString("integration_id"), window, resultSet.getString("tenant"),
                        resultSet.getString("provider"), resultSet.getString("operation"),
                        resultSet.getLong("request_volume"), resultSet.getLong("failure_count"),
                        resultSet.getLong("auth_failures"), resultSet.getDouble("error_rate"),
                        resultSet.getLong("p95_latency"), instant(resultSet, "last_success"),
                        instant(resultSet, "last_event"), instant(resultSet, "telemetry_received"), List.of()))
                .optional()
                .orElseThrow(() -> new IllegalStateException("No request metrics found for " + integrationId));

        return new IntegrationMetrics(snapshot.integrationId(), snapshot.window(), snapshot.tenant(),
                snapshot.provider(), snapshot.operation(), snapshot.requestVolume(), snapshot.failureCount(),
                snapshot.authenticationFailures(), snapshot.errorRate(), snapshot.p95Latency(),
                snapshot.lastSuccess(), snapshot.lastEvent(), snapshot.telemetryReceived(), trends(integrationId, spec));
    }

    private List<MetricTrendPoint> trends(String integrationId, WindowSpec spec) {
        return jdbc.sql("""
                        SELECT to_char(bucket, 'MM-DD HH24:MI') AS time,
                               COALESCE(100.0 * COUNT(*) FILTER (WHERE outcome <> 'success') / NULLIF(COUNT(*), 0), 0) AS error_rate,
                               COALESCE(percentile_disc(0.95) WITHIN GROUP (ORDER BY latency_ms), 0) AS p95_latency
                        FROM (
                            SELECT date_bin(make_interval(secs => :bucketSeconds), occurred_at,
                                            TIMESTAMPTZ '2000-01-01') AS bucket, outcome, latency_ms
                            FROM command.request_events
                            WHERE integration_id = :integrationId
                              AND occurred_at >= now() - make_interval(secs => :windowSeconds)
                        ) points
                        GROUP BY bucket ORDER BY bucket
                        """)
                .param("integrationId", integrationId)
                .param("windowSeconds", spec.windowSeconds())
                .param("bucketSeconds", spec.bucketSeconds())
                .query((resultSet, rowNumber) -> new MetricTrendPoint(resultSet.getString("time"),
                        resultSet.getDouble("error_rate"), resultSet.getLong("p95_latency")))
                .list();
    }

    private static Instant instant(ResultSet resultSet, String column) throws SQLException {
        var timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private record WindowSpec(long windowSeconds, long bucketSeconds) {
        private static WindowSpec forKey(String window) {
            return switch (window) {
                case "15m" -> new WindowSpec(900, 60);
                case "1h" -> new WindowSpec(3600, 300);
                case "24h" -> new WindowSpec(86_400, 3600);
                case "7d" -> new WindowSpec(604_800, 21_600);
                default -> throw new IllegalArgumentException("Unsupported metrics window");
            };
        }
    }
}
