package pl.piomin.services.apiintegrationhealth.eventstore;

import pl.piomin.services.apiintegrationhealth.integration.domain.AlertOpened;
import pl.piomin.services.apiintegrationhealth.integration.domain.AlertResolved;
import pl.piomin.services.apiintegrationhealth.integration.domain.ExplanationGenerated;
import pl.piomin.services.apiintegrationhealth.integration.domain.FeedbackRecorded;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationEvaluated;
import pl.piomin.services.apiintegrationhealth.integration.domain.IntegrationHealthEvent;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class EventTypes {
    private final Map<String, Class<? extends IntegrationHealthEvent>> types;
    private final JsonMapper jsonMapper;

    public EventTypes(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
        this.types = Stream.of(IntegrationEvaluated.class, AlertOpened.class, AlertResolved.class,
                        ExplanationGenerated.class, FeedbackRecorded.class)
                .collect(Collectors.toUnmodifiableMap(Class::getSimpleName,
                        type -> type.asSubclass(IntegrationHealthEvent.class)));
    }

    public String name(IntegrationHealthEvent event) {
        return event.getClass().getSimpleName();
    }

    public String serialize(Object value) {
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not serialize event", exception);
        }
    }

    public IntegrationHealthEvent deserialize(String eventType, String payload) {
        Class<? extends IntegrationHealthEvent> type = types.get(eventType);
        if (type == null) {
            throw new IllegalStateException("Unknown event type: " + eventType);
        }
        try {
            return jsonMapper.readValue(payload, type);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not deserialize event type " + eventType, exception);
        }
    }
}