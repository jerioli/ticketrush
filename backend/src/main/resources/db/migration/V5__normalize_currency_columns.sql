ALTER TABLE events
    ALTER COLUMN currency TYPE VARCHAR(3)
    USING currency::VARCHAR(3);

ALTER TABLE ticket_categories
    ALTER COLUMN currency TYPE VARCHAR(3)
    USING currency::VARCHAR(3);
