CREATE TABLE venues (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    address VARCHAR(500),
    city VARCHAR(120),
    country VARCHAR(120),
    timezone VARCHAR(100) NOT NULL DEFAULT 'UTC',
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    created_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE venue_sections (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    venue_id UUID NOT NULL REFERENCES venues(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    default_category VARCHAR(32) NOT NULL DEFAULT 'REGULAR',
    rows_count INTEGER NOT NULL CHECK (rows_count > 0),
    seats_per_row INTEGER NOT NULL CHECK (seats_per_row > 0),
    UNIQUE (venue_id, name)
);

CREATE TABLE venue_seats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    section_id UUID NOT NULL REFERENCES venue_sections(id) ON DELETE CASCADE,
    row_label VARCHAR(20) NOT NULL,
    seat_number VARCHAR(20) NOT NULL,
    label VARCHAR(40) NOT NULL,
    is_usable BOOLEAN NOT NULL DEFAULT true,
    UNIQUE (section_id, row_label, seat_number)
);

CREATE TABLE events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organizer_id UUID NOT NULL REFERENCES users(id),
    venue_id UUID NOT NULL REFERENCES venues(id),
    title VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    banner_url VARCHAR(1024),
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    sale_start_at TIMESTAMPTZ NOT NULL,
    sale_end_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    max_per_customer INTEGER NOT NULL DEFAULT 6 CHECK (max_per_customer > 0),
    currency CHAR(3) NOT NULL DEFAULT 'USD',
    waiting_room_enabled BOOLEAN NOT NULL DEFAULT false,
    waiting_room_capacity INTEGER CHECK (waiting_room_capacity IS NULL OR waiting_room_capacity > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_event_time_order CHECK (starts_at < ends_at),
    CONSTRAINT chk_sale_time_order CHECK (sale_start_at < sale_end_at),
    CONSTRAINT chk_event_status CHECK (status IN (
        'DRAFT', 'PUBLISHED', 'ON_SALE', 'SOLD_OUT', 'COMPLETED', 'CANCELLED'
    ))
);

CREATE TABLE ticket_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id UUID NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    category_code VARCHAR(32) NOT NULL,
    price_minor BIGINT NOT NULL CHECK (price_minor >= 0),
    currency CHAR(3) NOT NULL DEFAULT 'USD',
    description TEXT,
    UNIQUE (event_id, name),
    CONSTRAINT chk_category_code CHECK (category_code IN (
        'VIP', 'PREMIUM', 'REGULAR', 'GENERAL_ADMISSION'
    ))
);

CREATE TABLE event_seats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id UUID NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    venue_seat_id UUID NOT NULL REFERENCES venue_seats(id),
    category_id UUID NOT NULL REFERENCES ticket_categories(id),
    label VARCHAR(40) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (event_id, venue_seat_id),
    CONSTRAINT chk_event_seat_status CHECK (status IN (
        'AVAILABLE', 'RESERVED', 'SOLD', 'UNAVAILABLE'
    ))
);

CREATE INDEX idx_venues_city_name ON venues(city, name);
CREATE INDEX idx_events_status_starts_at ON events(status, starts_at);
CREATE INDEX idx_events_organizer_id ON events(organizer_id);
CREATE INDEX idx_events_sale_window ON events(sale_start_at, sale_end_at);
CREATE INDEX idx_ticket_categories_event_id ON ticket_categories(event_id);
CREATE INDEX idx_event_seats_event_status ON event_seats(event_id, status);
CREATE INDEX idx_event_seats_event_category ON event_seats(event_id, category_id);
