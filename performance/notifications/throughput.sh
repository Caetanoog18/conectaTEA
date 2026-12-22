#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")/../.."

mode="${1:-}"
batch="${2:-}"

if [[ ! "$mode" =~ ^ms[12]$ ]]; then
    echo "Modo inválido. Use ms1 ou ms2."
    exit 1
fi

if [[ ! "$batch" =~ ^[0-9]{13}$ ]]; then
    echo "Identificador de lote inválido."
    exit 1
fi

ids="$(
    bash ops/notifications/stack.sh db <<SQL |
\pset tuples_only on
\pset format unaligned

SELECT o.id
FROM invitation_outbox o
JOIN user_invitations i
    ON i.id = o.invitation_id
WHERE i.email ~ '^throughput-${mode}-${batch}-[0-9]+@example[.]org$'
ORDER BY o.id;
SQL
    grep -E '^[0-9a-f-]{36}$' || true
)"

count="$(
    printf '%s\n' "$ids" |
        grep -cE '^[0-9a-f-]{36}$' || true
)"

if [[ "$count" != "100" ]]; then
    echo "Esperados 100 eventos. Encontrados: $count"
    exit 1
fi

values="$(
    printf '%s\n' "$ids" |
        awk '{print "(\047" $1 "\047::uuid)"}' |
        paste -sd, -
)"

bash ops/notifications/stack.sh inbox <<SQL

WITH expected(event_id) AS (
    VALUES $values
),
measurements AS (
    SELECT
        e.event_id,
        n.status,
        n.received_at,
        n.completed_at,
        n.reported_at,
        n.attempts
    FROM expected e
    LEFT JOIN notification_inbox n
        ON n.event_id = e.event_id
)
SELECT
    '${mode}' AS mode,
    '${batch}' AS batch,
    COUNT(*) AS expected,
    COUNT(received_at) AS received,
    COUNT(*) FILTER (
        WHERE status = 'SENT'
    ) AS delivered,
    COUNT(*) FILTER (
        WHERE status = 'DEAD'
    ) AS failed,
    COUNT(*) FILTER (
        WHERE status = 'CANCELLED'
    ) AS cancelled,
    COUNT(*) FILTER (
        WHERE status IN ('PENDING', 'PROCESSING')
    ) AS pending,
    COUNT(reported_at) AS reported,
    ROUND(
        AVG(attempts)::numeric,
        3
    ) AS average_attempts,
    MIN(received_at) AS first_received,
    MAX(completed_at) AS last_completed,
    CASE
        WHEN COUNT(*) FILTER (
            WHERE status = 'SENT'
        ) = 100
        THEN ROUND(
            EXTRACT(
                EPOCH FROM (
                    MAX(completed_at) - MIN(received_at)
                )
            )::numeric,
            3
        )
    END AS duration_seconds,
    CASE
        WHEN COUNT(*) FILTER (
            WHERE status = 'SENT'
        ) = 100
        THEN ROUND(
            (
                100.0 / NULLIF(
                    EXTRACT(
                        EPOCH FROM (
                            MAX(completed_at) - MIN(received_at)
                        )
                    ),
                    0
                )
            )::numeric,
            3
        )
    END AS notifications_per_second
FROM measurements;

SQL