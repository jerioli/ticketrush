UPDATE events
SET waiting_room_enabled = FALSE,
    waiting_room_capacity = NULL
WHERE slug = 'ticketrush-demo-night';
