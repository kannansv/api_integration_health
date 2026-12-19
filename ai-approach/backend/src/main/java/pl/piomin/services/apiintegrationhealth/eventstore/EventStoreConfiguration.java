package pl.piomin.services.apiintegrationhealth.eventstore;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class EventStoreConfiguration {
    @Bean
    EventTypes eventTypes(JsonMapper jsonMapper) {
        return new EventTypes(jsonMapper);
    }
}