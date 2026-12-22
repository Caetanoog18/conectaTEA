WITH deliveries AS (
    SELECT
        split_part(i.email, '-', 3) AS batch,
        o.status,
        o.attempts,
        EXTRACT(
                EPOCH FROM (o.completed_at - o.created_at)
        ) * 1000 AS elapsed_ms
    FROM invitation_outbox o
             JOIN user_invitations i
                  ON i.id = o.invitation_id
    WHERE i.email ~ '^benchmark-async-[0-9]+-[0-9]+@example.org$'
    AND CASE
    WHEN i.email ~ '^benchmark-async-[0-9]+-[0-9]+@example.org$'
    THEN split_part(
    split_part(i.email, '@', 1),
    '-',
    4
    )::numeric >= 3
    ELSE FALSE
END
)
SELECT
    batch,
    COUNT(*) AS total,

    COUNT(*) FILTER (
        WHERE status = 'SENT'
    ) AS delivered,

    COUNT(*) FILTER (
        WHERE status = 'PENDING'
    ) AS pending,

    COUNT(*) FILTER (
        WHERE status IN ('DEAD', 'DEAD_PENDING')
    ) AS failed,

    COUNT(*) FILTER (
        WHERE status = 'CANCELLED'
    ) AS cancelled,

    ROUND(
            AVG(elapsed_ms) FILTER (
            WHERE status = 'SENT'
        )::numeric,
            3
    ) AS average_ms,

    ROUND(
            (
                percentile_cont(0.50)
                    WITHIN GROUP (ORDER BY elapsed_ms)
            FILTER (WHERE status = 'SENT')
                )::numeric,
            3
    ) AS median_ms,

    ROUND(
            (
                percentile_cont(0.95)
                    WITHIN GROUP (ORDER BY elapsed_ms)
            FILTER (WHERE status = 'SENT')
                )::numeric,
            3
    ) AS p95_ms,

    ROUND(
            MIN(elapsed_ms) FILTER (
            WHERE status = 'SENT'
        )::numeric,
            3
    ) AS minimum_ms,

    ROUND(
            MAX(elapsed_ms) FILTER (
            WHERE status = 'SENT'
        )::numeric,
            3
    ) AS maximum_ms

FROM deliveries
GROUP BY batch
ORDER BY batch;