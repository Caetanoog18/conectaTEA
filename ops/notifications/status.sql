SELECT
    status,
    COUNT(*) AS total,
    MAX(attempts) AS maximum_attempts,
    COUNT(*) FILTER (
        WHERE reported_at IS NOT NULL
    ) AS reported
FROM notification_inbox
GROUP BY status
ORDER BY status;

SELECT
    event_id,
    status,
    attempts,
    last_error,
    processing_until,
    next_attempt_at,
    completed_at,
    reported_at
FROM notification_inbox
ORDER BY received_at DESC
    LIMIT 10;