CREATE TABLE processed_events (
    event_id     UUID                        NOT NULL,
    event_type   VARCHAR(60)                 NOT NULL,
    processed_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_processed_events PRIMARY KEY (event_id)
);

CREATE TABLE lot_events (
    event_id        UUID                        NOT NULL,
    lot_id          UUID                        NOT NULL,
    sequence_number BIGINT                      NOT NULL,
    event_type      VARCHAR(60)                 NOT NULL,
    event_version   INTEGER                     NOT NULL,
    payload         TEXT                        NOT NULL,
    actor_id        VARCHAR(100)                NOT NULL,
    occurred_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    previous_hash   VARCHAR(64)                 NOT NULL,
    event_hash      VARCHAR(64)                 NOT NULL,
    CONSTRAINT pk_lot_events PRIMARY KEY (event_id),
    CONSTRAINT uq_lot_events_lot_sequence UNIQUE (lot_id, sequence_number)
);

CREATE TABLE invoice_status (
    access_key   VARCHAR(44)                 NOT NULL,
    status       VARCHAR(20)                 NOT NULL,
    validated_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_invoice_status PRIMARY KEY (access_key)
);

CREATE TABLE certificates (
    certificate_code  VARCHAR(30)                 NOT NULL,
    lot_id            UUID                        NOT NULL,
    status            VARCHAR(10)                 NOT NULL,
    issued_at         TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    snapshot          TEXT                        NOT NULL,
    verification_hash VARCHAR(64)                 NOT NULL,
    revoked_at        TIMESTAMP(6) WITH TIME ZONE,
    revoked_by        VARCHAR(100),
    revocation_reason VARCHAR(500),
    lock_version      BIGINT                      NOT NULL,
    CONSTRAINT pk_certificates PRIMARY KEY (certificate_code)
);

CREATE INDEX ix_certificates_lot ON certificates (lot_id);
