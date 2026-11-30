-- Audit log (PRD 2.7). Append-only: the application only inserts and reads. Runs on MySQL 8 and on H2.
-- actor_user_id and entity_id have no foreign keys, so an entry never depends on another row.

CREATE TABLE audit_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    occurred_at   DATETIME(6)  NOT NULL,
    actor_user_id BIGINT,
    actor_email   VARCHAR(254),
    action        VARCHAR(50)  NOT NULL,
    entity_type   VARCHAR(50),
    entity_id     BIGINT,
    details       VARCHAR(255),
    PRIMARY KEY (id)
);

CREATE INDEX idx_audit_log_occurred_at ON audit_log (occurred_at, id);
