package pl.piomin.services.apiintegrationhealth.eventstore;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.piomin.services.apiintegrationhealth.integration.domain.DomainRuleException;

import java.util.UUID;
import java.util.Optional;

@Component
public class IntegrationStreams {
    private final JdbcClient jdbc;

    public IntegrationStreams(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
        public UUID getOrCreate(String integrationId, String tenant, String provider, String operation) {
        UUID candidate = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO command.integration_streams (integration_id, stream_id, tenant, provider, operation)
                VALUES (:integrationId, :streamId, :tenant, :provider, :operation)
                        ON CONFLICT (integration_id) DO NOTHING
                        """)
                .param("integrationId", integrationId)
                .param("streamId", candidate)
            .param("tenant", tenant)
            .param("provider", provider)
            .param("operation", operation)
                .update();
        StreamIdentity identity = jdbc.sql("""
                SELECT stream_id, tenant, provider, operation
                FROM command.integration_streams WHERE integration_id = :integrationId
                """)
                .param("integrationId", integrationId)
            .query((resultSet, rowNumber) -> new StreamIdentity(
                resultSet.getObject("stream_id", UUID.class), resultSet.getString("tenant"),
                resultSet.getString("provider"), resultSet.getString("operation")))
                .single();
        if (!identity.tenant().equals(tenant) || !identity.provider().equals(provider)
            || !identity.operation().equals(operation)) {
            throw new DomainRuleException("Integration identifier is already registered to another tenant or provider");
        }
        return identity.streamId();
    }

    public String integrationId(UUID streamId) {
        return jdbc.sql("SELECT integration_id FROM command.integration_streams WHERE stream_id = :streamId")
                .param("streamId", streamId)
                .query(String.class)
                .optional()
                .orElseThrow(() -> new IllegalStateException("Unknown integration stream " + streamId));
    }

    public Optional<UUID> find(String integrationId) {
        return jdbc.sql("SELECT stream_id FROM command.integration_streams WHERE integration_id = :integrationId")
                .param("integrationId", integrationId)
                .query(UUID.class)
                .optional();
    }

    private record StreamIdentity(UUID streamId, String tenant, String provider, String operation) {
    }
}