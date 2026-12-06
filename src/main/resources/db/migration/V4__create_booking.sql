-- Bookings (PRD 2.4). Runs on MySQL 8 and on H2.
-- A guest books a room type for a date range; the room number is assigned at check-in, later.
-- Bookings are never deleted: they are cancelled. The foreign keys also give customer_id its index.

CREATE TABLE booking (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6)   NOT NULL,
    created_by       VARCHAR(255),
    customer_id      BIGINT        NOT NULL,
    room_type_id     BIGINT        NOT NULL,
    check_in         DATE          NOT NULL,
    check_out        DATE          NOT NULL,
    guests           INT           NOT NULL,
    nights           INT           NOT NULL,
    nightly_rate     DECIMAL(10,2) NOT NULL,
    total_amount     DECIMAL(10,2) NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    booked_at        DATETIME(6)   NOT NULL,
    cancelled_at     DATETIME(6),
    cancellation_fee DECIMAL(10,2) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_booking_customer FOREIGN KEY (customer_id) REFERENCES user_profile (id),
    CONSTRAINT fk_booking_room_type FOREIGN KEY (room_type_id) REFERENCES room_type (id),
    CONSTRAINT ck_booking_dates CHECK (check_out > check_in),
    CONSTRAINT ck_booking_guests CHECK (guests >= 1),
    CONSTRAINT ck_booking_nights CHECK (nights >= 1)
);

-- The availability check looks up one room type and a date range.
CREATE INDEX idx_booking_room_type_dates ON booking (room_type_id, check_in, check_out);
