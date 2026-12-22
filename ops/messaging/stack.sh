#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")/../.."

export LOCAL_UID="$(id -u)"
export LOCAL_GID="$(id -g)"

dc=(
    docker compose
    -p conectatea-messaging
    --env-file .env.messaging
    -f compose.messaging.yaml
)

case "${1:-}" in
    check)
        "${dc[@]}" config --quiet
        ;;
    broker)
        "${dc[@]}" up -d --wait --wait-timeout 180 rabbitmq
        ;;
    up)
        "${dc[@]}" up -d --build --wait --wait-timeout 300
        ;;
    ps)
        "${dc[@]}" ps -a
        ;;
    queues)
        "${dc[@]}" exec -T rabbitmq \
            rabbitmqctl list_queues -p conectatea \
            name messages_ready messages_unacknowledged consumers
        ;;
    stop-broker)
        "${dc[@]}" stop rabbitmq
        ;;
    start-broker)
        "${dc[@]}" start rabbitmq
        ;;
    stop-mail)
        "${dc[@]}" stop mailpit
        ;;
    start-mail)
        "${dc[@]}" start mailpit
        ;;
    db)
        "${dc[@]}" exec -T postgres \
            psql -X -v ON_ERROR_STOP=1 \
            -U conectatea -d conectatea_messaging
        ;;
    stop)
        "${dc[@]}" stop
        ;;
    *)
        echo "Usage: check|broker|up|ps|queues|stop-broker|start-broker|stop-mail|start-mail|db|stop"
        exit 2
        ;;
esac