CREATE TABLE bookings (
    id VARCHAR(36) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    show_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE booking_seats (
    booking_id VARCHAR(36) NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    seat_order INTEGER NOT NULL,
    seat_id BIGINT NOT NULL,
    PRIMARY KEY (booking_id, seat_order)
);

CREATE INDEX idx_bookings_user_created ON bookings(user_id, created_at DESC);
