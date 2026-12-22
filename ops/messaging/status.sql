SELECT
    status,
    COUNT(*) AS events,
    SUM(attempts) AS delivery_attempts,
    SUM(publish_attempts) AS publication_attempts
FROM invitation_outbox
GROUP BY status
ORDER BY status;

SELECT
    id,
    status,
    attempts,
    publish_attempts,
    last_error,
    created_at,
    next_attempt_at,
    completed_at,
    token_encrypted IS NOT NULL AS protected_token
FROM invitation_outbox
ORDER BY created_at DESC
    LIMIT 20;

SELECT
    COUNT(*) FILTER (
        WHERE status = 'SENT'
    ) AS sent,
    COUNT(*) FILTER (
        WHERE status = 'PENDING'
    ) AS pending,
    COUNT(*) FILTER (
        WHERE status = 'CANCELLED'
    ) AS cancelled,
    COUNT(*) FILTER (
        WHERE status IN ('DEAD_PENDING', 'DEAD')
    ) AS failed
FROM invitation_outbox;