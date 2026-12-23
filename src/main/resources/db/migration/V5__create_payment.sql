CREATE TABLE payment(
 id               BIGINT        NOT NULL AUTO_INCREMENT,
created_at       DATETIME(6)   NOT NULL,
updated_at       DATETIME(6)   NOT NULL,
created_by       VARCHAR(255),
updated_by       VARCHAR(255),
 booking_id        BIGINT        NOT NULL,
 entry_type         VARCHAR(20)   NOT NULL,
 method             VARCHAR(20)     NOT NULL,
 status             VARCHAR(20)     NOT NULL,
 amount             DECIMAL(10,2)   NOT NULL,
 gateway_reference  VARCHAR(100),
 idempotency_key    VARCHAR(64)     NOT NULL UNIQUE,
 reason             VARCHAR(255),
 related_payment_id BIGINT,
    PRIMARY KEY (id),
 CONSTRAINT fk_payment_booking FOREIGN KEY (booking_id) REFERENCES booking (id),
 CONSTRAINT fk_payment_related FOREIGN KEY (related_payment_id) REFERENCES payment (id),
 CONSTRAINT chk_payment_amount CHECK (amount > 0)

);