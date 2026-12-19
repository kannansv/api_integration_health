package pl.piomin.services.apiintegrationhealth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;
import pl.piomin.services.apiintegrationhealth.integration.command.AiProperties;
import pl.piomin.services.apiintegrationhealth.config.EvaluationProperties;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({AiProperties.class, EvaluationProperties.class})
public class ApiIntegrationHealthApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiIntegrationHealthApplication.class, args);
    }
}