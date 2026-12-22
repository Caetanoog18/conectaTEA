#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")/../.."

export LOCAL_UID="$(id -u)"
export LOCAL_GID="$(id -g)"

dc=(
    docker compose
    -p conectatea-notifications
    --env-file .env.messaging
    --env-file .env.notification
    -f compose.messaging.yaml
    -f compose.notifications.yaml
    -f compose.distributed.yaml
)

case "${1:-}" in
    check)
        "${dc[@]}" config --quiet
        echo "Configuração válida."
        ;;

    up)
        "${dc[@]}" up \
            -d \
            --build \
            --wait \
            --wait-timeout 360
        ;;

    ps)
        "${dc[@]}" ps -a
        ;;

    logs)
        "${dc[@]}" logs \
            --tail 150 \
            "${2:-notification-service}"
        ;;

    db)
        "${dc[@]}" exec -T postgres \
            psql -X -v ON_ERROR_STOP=1 \
            -U conectatea \
            -d conectatea_messaging
        ;;

    inbox)
        "${dc[@]}" exec -T notification-postgres \
            psql -X -v ON_ERROR_STOP=1 \
            -U notification_app \
            -d conectatea_notifications
        ;;

    queues)
        "${dc[@]}" exec -T rabbitmq \
            rabbitmqctl list_queues \
            -p conectatea \
            name \
            messages_ready \
            messages_unacknowledged \
            consumers
        ;;

    scale)
        replicas="${2:-1}"

        if [[ ! "$replicas" =~ ^[1-3]$ ]]; then
            echo "Use entre 1 e 3 réplicas."
            exit 1
        fi

        "${dc[@]}" up \
            -d \
            --no-deps \
            --scale notification-service="$replicas" \
            notification-service
        ;;

    health)
        for container in $("${dc[@]}" ps -q notification-service); do
            echo "Container: $container"

            docker exec "$container" \
                wget -qO- \
                http://127.0.0.1:8092/actuator/health

            echo
        done
        ;;

    stop-worker)
        "${dc[@]}" stop notification-service
        ;;

    start-worker)
        "${dc[@]}" start notification-service
        ;;

    stop-mail)
        "${dc[@]}" stop mailpit
        ;;

    start-mail)
        "${dc[@]}" start mailpit
        ;;

    stop-broker)
        "${dc[@]}" stop rabbitmq
        ;;

    start-broker)
        "${dc[@]}" start rabbitmq
        ;;

    stop-api)
        "${dc[@]}" stop backend
        ;;

    start-api)
        "${dc[@]}" start backend
        ;;

    stop-inbox)
        "${dc[@]}" stop notification-postgres
        ;;

    start-inbox)
        "${dc[@]}" start notification-postgres
        ;;

    stop)
        "${dc[@]}" stop
        ;;

    *)
        echo "Comando inválido."
        exit 2
        ;;
esac