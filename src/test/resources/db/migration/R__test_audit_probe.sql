-- Tests only: the table for the AuditProbe entity in BaseEntityAuditingTest.
CREATE TABLE IF NOT EXISTS audit_probe (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    created_by VARCHAR(255),
    PRIMARY KEY (id)
);
