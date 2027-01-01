-- The root package of the application is com.phs instead of vn.phsms. Modulith finds the event and the listener of a row
-- by the names of their classes, and only logs a warning for a class that does not exist: without this, an event that
-- waits to be published again would never reach its listener.
update events.event_publication
set event_type  = replace(event_type, 'vn.phsms.', 'com.phs.'),
    listener_id = replace(listener_id, 'vn.phsms.', 'com.phs.')
where event_type like 'vn.phsms.%'
   or listener_id like 'vn.phsms.%';
