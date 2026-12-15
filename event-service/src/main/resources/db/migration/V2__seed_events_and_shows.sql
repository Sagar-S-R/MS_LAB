INSERT INTO events (title, description, category, created_at) VALUES
    ('The City Lights', 'A live music night featuring local artists.', 'Concert', CURRENT_TIMESTAMP),
    ('Laugh Out Loud', 'An evening of stand-up comedy.', 'Comedy', CURRENT_TIMESTAMP);

INSERT INTO shows (event_id, venue, starts_at) VALUES
    (1, 'MSRIT Auditorium', CURRENT_TIMESTAMP + INTERVAL '7 days'),
    (2, 'Bengaluru Comedy Club', CURRENT_TIMESTAMP + INTERVAL '10 days');

INSERT INTO show_seats (show_id, seat_number)
SELECT shows.id, 'S' || seats.seat_number
FROM shows
CROSS JOIN generate_series(1, 20) AS seats(seat_number);
