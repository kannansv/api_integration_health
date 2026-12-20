package pl.piomin.services.apiintegrationhealth.integration.command;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

@Repository
public class FeedbackCorrectionRepository {
    private final JdbcClient jdbc;

    public FeedbackCorrectionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void store(String integrationId, Instant submittedAt, String correction) {
        jdbc.sql("""
                        INSERT INTO command.ai_feedback_correction (integration_id, submitted_at, correction)
                        VALUES (:integrationId, :submittedAt, :correction)
                        """)
                .param("integrationId", integrationId)
                .param("submittedAt", Timestamp.from(submittedAt))
                .param("correction", correction)
                .update();
    }
}