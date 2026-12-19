package pl.piomin.services.apiintegrationhealth.integration.projection;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.piomin.services.apiintegrationhealth.eventstore.EventStore;
import pl.piomin.services.apiintegrationhealth.eventstore.StoredEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@Component
public class Subscriptions {
    private final JdbcClient jdbc;
    private final EventStore eventStore;

    public Subscriptions(JdbcClient jdbc, EventStore eventStore) {
        this.jdbc = jdbc;
        this.eventStore = eventStore;
    }

    @Transactional
    public void poll(String name, Consumer<StoredEvent> projection) {
        Optional<Long> checkpoint = jdbc.sql("""
                        SELECT position FROM query.projection_checkpoint
                        WHERE name = :name FOR UPDATE SKIP LOCKED
                        """)
                .param("name", name)
                .query(Long.class)
                .optional();
        if (checkpoint.isEmpty()) {
            return;
        }
        List<StoredEvent> events = eventStore.readAfter(checkpoint.get(), 100);
        if (events.isEmpty()) {
            return;
        }
        events.forEach(projection);
        jdbc.sql("UPDATE query.projection_checkpoint SET position = :position WHERE name = :name")
                .param("position", events.getLast().globalSeq())
                .param("name", name)
                .update();
    }

    @Transactional
    public void reset(String name) {
        jdbc.sql("UPDATE query.projection_checkpoint SET position = 0 WHERE name = :name")
                .param("name", name)
                .update();
    }
}