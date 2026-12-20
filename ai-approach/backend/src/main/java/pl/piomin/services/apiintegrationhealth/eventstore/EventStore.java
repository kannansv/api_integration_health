package pl.piomin.services.apiintegrationhealth.eventstore;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealthEvent;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class EventStore {
    private static final long APPEND_LOCK = 7_310_001L;

    private final JdbcClient jdbc;
    private final EventTypes eventTypes;

    public EventStore(JdbcClient jdbc, EventTypes eventTypes) {
        this.jdbc = jdbc;
        this.eventTypes = eventTypes;
    }

    public List<StoredEvent> load(UUID streamId) {
        return jdbc.sql("""
                        SELECT global_seq, stream_id, version, event_type, payload::text AS payload, occurred_at
                        FROM command.event_store WHERE stream_id = :streamId ORDER BY version
                        """)
                .param("streamId", streamId)
                .query(this::mapEvent)
                .list();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long append(UUID streamId, long expectedVersion, List<? extends IntegrationHealthEvent> events,
                       Map<String, String> metadata) {
        jdbc.sql("SELECT pg_advisory_xact_lock(:key)")
                .param("key", APPEND_LOCK)
                .query((resultSet, rowNumber) -> resultSet.getObject(1))
                .single();

        long version = expectedVersion;
        try {
            for (IntegrationHealthEvent event : events) {
                jdbc.sql("""
                                INSERT INTO command.event_store
                                    (stream_id, stream_type, version, event_type, payload, metadata, occurred_at)
                                VALUES
                                    (:streamId, 'IntegrationHealth', :version, :eventType,
                                     CAST(:payload AS jsonb), CAST(:metadata AS jsonb), :occurredAt)
                                """)
                        .param("streamId", streamId)
                        .param("version", ++version)
                        .param("eventType", eventTypes.name(event))
                        .param("payload", eventTypes.serialize(event))
                        .param("metadata", eventTypes.serialize(metadata))
                        .param("occurredAt", Timestamp.from(Instant.now()))
                        .update();
            }
        } catch (DuplicateKeyException exception) {
            throw new OptimisticLockingFailureException("Integration stream was changed by another command", exception);
        }
        return version;
    }

    public List<StoredEvent> readAfter(long position, int limit) {
        return jdbc.sql("""
                        SELECT global_seq, stream_id, version, event_type, payload::text AS payload, occurred_at
                        FROM command.event_store WHERE global_seq > :position ORDER BY global_seq LIMIT :limit
                        """)
                .param("position", position)
                .param("limit", limit)
                .query(this::mapEvent)
                .list();
    }

    private StoredEvent mapEvent(ResultSet resultSet, int rowNumber) throws SQLException {
        return new StoredEvent(resultSet.getLong("global_seq"), resultSet.getObject("stream_id", UUID.class),
                resultSet.getLong("version"), eventTypes.deserialize(resultSet.getString("event_type"),
                resultSet.getString("payload")), resultSet.getTimestamp("occurred_at").toInstant());
    }
}