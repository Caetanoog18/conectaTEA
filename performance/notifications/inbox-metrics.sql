WITH measurements AS (
    SELECT
        status,
        attempts,
        EXTRACT(
                EPOCH FROM (completed_at - received_at)
        ) * 1000 AS processing_ms,
        EXTRACT(
                EPOCH FROM (reported_at - completed_at)
        ) * 1000 AS reporting_ms
    FROM notification_inbox
    WHERE completed_at IS NOT NULL
)
SELECT
    status,
    COUNT(*) AS total,
    ROUND(AVG(attempts)::numeric, 3) AS average_attempts,
    ROUND(AVG(processing_ms)::numeric, 3) AS processing_ms,
    ROUND(
            (
                percentile_cont(0.95)
                    WITHIN GROUP (ORDER BY processing_ms)
                )::numeric,
            3
    ) AS processing_p95_ms,
    ROUND(AVG(reporting_ms)::numeric, 3) AS reporting_ms
FROM measurements
GROUP BY status
ORDER BY status;