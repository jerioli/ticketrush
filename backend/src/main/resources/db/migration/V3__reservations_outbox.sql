CREATE TABLE idempotency_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    principal_id VARCHAR(255) NOT NULL,
    idem_key VARCHAR(255) NOT NULL,
    method VARCHAR(16) NOT NULL,
    path VARCHAR(512) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    response_status INTEGER,
    response_body TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    UNIQUE (principal_id, idem_key),
    CONSTRAINT chk_idempotency_status CHECK (status IN ('PENDING', 'COMPLETED'))
);

CREATE TABLE reservations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id),
    event_id UUID NOT NULL REFERENCES events(id),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMPTZ NOT NULL,
    confirmed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_reservation_status CHECK (status IN (
        'ACTIVE', 'CONFIRMED', 'EXPIRED', 'CANCELLED'
    ))
);

CREATE TABLE reservation_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reservation_id UUID NOT NULL REFERENCES reservations(id) ON DELETE CASCADE,
    event_seat_id UUID NOT NULL REFERENCES event_seats(id),
    category_id UUID NOT NULL REFERENCES ticket_categories(id),
    price_minor BIGINT NOT NULL CHECK (price_minor >= 0),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT chk_reservation_item_status CHECK (status IN (
        'ACTIVE', 'CONFIRMED', 'EXPIRED', 'CANCELLED'
    ))
);

ALTER TABLE event_seats
    ADD COLUMN current_reservation_id UUID REFERENCES reservations(id);

CREATE UNIQUE INDEX uq_reservation_item_live
    ON reservation_items(event_seat_id)
    WHERE status IN ('ACTIVE', 'CONFIRMED');

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(80) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(120) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    processed_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PROCESSING', 'PROCESSED', 'FAILED'))
);

CREATE INDEX idx_reservations_user_status ON reservations(user_id, status);
CREATE INDEX idx_reservations_event_status ON reservations(event_id, status);
CREATE INDEX idx_reservations_expiry ON reservations(status, expires_at);
CREATE INDEX idx_reservation_items_reservation_id ON reservation_items(reservation_id);
CREATE INDEX idx_outbox_pending ON outbox_events(status, available_at);
