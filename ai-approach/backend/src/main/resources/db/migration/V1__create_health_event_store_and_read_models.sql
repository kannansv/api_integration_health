CREATE SCHEMA command;
CREATE SCHEMA query;

CREATE TABLE command.event_store (
    global_seq BIGINT GENERATED ALWAYS AS IDENTITY,
    stream_id UUID NOT NULL,
    stream_type VARCHAR(100) NOT NULL,
    version BIGINT NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    metadata JSONB NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_event_store PRIMARY KEY (global_seq),
    CONSTRAINT uk_event_store_stream_version UNIQUE (stream_id, version),
    CONSTRAINT ck_event_store_version CHECK (version > 0)
);

CREATE INDEX ix_event_store_stream ON command.event_store (stream_id, version);

CREATE FUNCTION command.reject_event_store_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'event_store is append-only';
END $$;

CREATE TRIGGER tr_event_store_append_only
    BEFORE UPDATE OR DELETE ON command.event_store
    FOR EACH ROW EXECUTE FUNCTION command.reject_event_store_change();

CREATE TABLE command.integration_streams (
    integration_id VARCHAR(120) NOT NULL,
    stream_id UUID NOT NULL,
    tenant VARCHAR(160) NOT NULL,
    provider VARCHAR(100) NOT NULL,
    operation VARCHAR(120) NOT NULL,
    CONSTRAINT pk_integration_streams PRIMARY KEY (integration_id),
    CONSTRAINT uk_integration_streams_stream UNIQUE (stream_id)
);

CREATE TABLE command.request_events (
    event_id VARCHAR(160) NOT NULL,
    integration_id VARCHAR(120) NOT NULL,
    tenant VARCHAR(160) NOT NULL,
    provider VARCHAR(100) NOT NULL,
    operation VARCHAR(120) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ingested_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    http_status INTEGER,
    outcome VARCHAR(24) NOT NULL,
    error_category VARCHAR(64) NOT NULL,
    latency_ms BIGINT,
    CONSTRAINT pk_request_events PRIMARY KEY (event_id),
    CONSTRAINT ck_request_event_http_status CHECK (http_status IS NULL OR http_status BETWEEN 100 AND 599),
    CONSTRAINT ck_request_event_latency CHECK (latency_ms IS NULL OR latency_ms >= 0)
);

CREATE INDEX ix_request_events_integration_time ON command.request_events (integration_id, occurred_at DESC);
CREATE INDEX ix_request_events_tenant_provider ON command.request_events (tenant, provider);

CREATE TABLE query.integration_view (
    id VARCHAR(120) NOT NULL,
    "window" VARCHAR(8) NOT NULL,
    stream_id UUID NOT NULL,
    tenant VARCHAR(160) NOT NULL,
    provider VARCHAR(100) NOT NULL,
    operation VARCHAR(120) NOT NULL,
    status VARCHAR(16) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    reason_codes JSONB NOT NULL,
    error_rate DOUBLE PRECISION NOT NULL,
    request_volume BIGINT NOT NULL,
    p95_latency BIGINT NOT NULL,
    last_success TIMESTAMP WITH TIME ZONE,
    last_event TIMESTAMP WITH TIME ZONE,
    telemetry_received TIMESTAMP WITH TIME ZONE,
    trend JSONB NOT NULL,
    version BIGINT NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ai_summary TEXT,
    ai_likely_causes JSONB,
    ai_suggested_checks JSONB,
    ai_evidence_references JSONB,
    ai_generated_at TIMESTAMP WITH TIME ZONE,
    ai_model VARCHAR(100),
    last_feedback VARCHAR(24),
    active_alert BOOLEAN NOT NULL DEFAULT FALSE,
    alert_severity VARCHAR(16),
    CONSTRAINT pk_integration_view PRIMARY KEY (id, "window"),
    CONSTRAINT ck_integration_view_status CHECK (status IN ('healthy', 'degraded', 'unhealthy', 'unknown')),
    CONSTRAINT ck_integration_view_window CHECK ("window" IN ('15m', '1h', '24h', '7d'))
);

CREATE INDEX ix_integration_view_status_provider ON query.integration_view (status, provider);
CREATE INDEX ix_integration_view_tenant ON query.integration_view (tenant);

CREATE TABLE query.projection_checkpoint (
    name VARCHAR(100) NOT NULL,
    position BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_projection_checkpoint PRIMARY KEY (name)
);

INSERT INTO query.projection_checkpoint (name, position) VALUES ('integration-health', 0);

CREATE TABLE query.health_history (
    global_seq BIGINT NOT NULL,
    integration_id VARCHAR(120) NOT NULL,
    "window" VARCHAR(8) NOT NULL,
    stream_version BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    reason_codes JSONB NOT NULL,
    error_rate DOUBLE PRECISION NOT NULL,
    request_volume BIGINT NOT NULL,
    p95_latency BIGINT NOT NULL,
    last_success TIMESTAMP WITH TIME ZONE,
    last_event TIMESTAMP WITH TIME ZONE,
    telemetry_received TIMESTAMP WITH TIME ZONE,
    trend JSONB NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_health_history PRIMARY KEY (global_seq)
);

CREATE INDEX ix_health_history_integration_seq ON query.health_history (integration_id, global_seq DESC);

CREATE TABLE command.ai_feedback_correction (
    integration_id VARCHAR(120) NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    correction TEXT NOT NULL,
    CONSTRAINT pk_ai_feedback_correction PRIMARY KEY (integration_id, submitted_at)
);