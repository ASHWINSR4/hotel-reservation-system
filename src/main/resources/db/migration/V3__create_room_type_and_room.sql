-- Room types and rooms (PRD 2.2). Runs on MySQL 8 and on H2.
-- Rows are never deleted: room types and rooms are deactivated with the active flag.

CREATE TABLE room_type (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    created_at   DATETIME(6)   NOT NULL,
    updated_at   DATETIME(6)   NOT NULL,
    created_by   VARCHAR(255),
    name         VARCHAR(100)  NOT NULL,
    description  VARCHAR(1000),
    nightly_rate DECIMAL(10,2) NOT NULL,
    max_guests   INT           NOT NULL,
    amenities    VARCHAR(255),
    active       BOOLEAN       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_room_type_name UNIQUE (name),
    CONSTRAINT ck_room_type_rate CHECK (nightly_rate > 0),
    CONSTRAINT ck_room_type_max_guests CHECK (max_guests >= 1)
);

CREATE TABLE room (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    created_by    VARCHAR(255),
    room_number   VARCHAR(20) NOT NULL,
    floor_number  INT         NOT NULL,
    room_type_id  BIGINT      NOT NULL,
    status        VARCHAR(20) NOT NULL,
    active        BOOLEAN     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_room_room_number UNIQUE (room_number),
    CONSTRAINT fk_room_room_type FOREIGN KEY (room_type_id) REFERENCES room_type (id)
);
