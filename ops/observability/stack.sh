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
    --env-file .env.observability
    -f compose.messaging.yaml
    -f compose.notifications.yaml
    -f compose.distributed.yaml
    -f compose.observability.yaml
)

enable_rabbit_metrics() {

    "${dc[@]}" exec -T rabbitmq \
        rabbitmq-plugins enable rabbitmq_prometheus
}

case "${1:-}" in

    check)

        test -f .env.messaging
        test -f .env.notification
        test -f .env.observability

        test -s \
            .observability/opentelemetry-javaagent.jar

        sha256sum -c \
            .observability/agent.sha256

        "${dc[@]}" config --quiet

        python3 -m json.tool \
            observability/grafana/dashboards/conectatea.json \
            > /dev/null

        echo "Configuração de observabilidade válida."

        ;;

    pull)

        "${dc[@]}" pull \
            prometheus \
            grafana \
            jaeger

        ;;

    up)

        "${dc[@]}" up \
            -d \
            --build \
            --wait \
            --wait-timeout 420

        enable_rabbit_metrics

        ;;

    ps)

        "${dc[@]}" ps -a

        ;;

    logs)

        "${dc[@]}" logs \
            --tail 150 \
            "${2:-prometheus}"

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
            --wait \
            --wait-timeout 240 \
            --scale notification-service="$replicas" \
            notification-service

        ;;

    db)

        "${dc[@]}" exec -T postgres \
            psql \
            -X \
            -v ON_ERROR_STOP=1 \
            -U conectatea \
            -d conectatea_messaging

        ;;

    inbox)

        "${dc[@]}" exec -T notification-postgres \
            psql \
            -X \
            -v ON_ERROR_STOP=1 \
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

    rabbit-metrics)

        enable_rabbit_metrics

        ;;

    validate-prometheus)

        "${dc[@]}" exec -T prometheus \
            promtool check config \
            /etc/prometheus/prometheus.yml

        "${dc[@]}" exec -T prometheus \
            promtool check rules \
            /etc/prometheus/alerts.yml

        ;;

    api-metrics)

        "${dc[@]}" exec -T backend \
            wget -qO- \
            http://127.0.0.1:9404/metrics

        ;;

    worker-metrics)

        for container in $(
            "${dc[@]}" ps -q notification-service
        ); do

            echo "# Container: $container"

            docker exec "$container" \
                wget -qO- \
                http://127.0.0.1:9404/metrics

        done

        ;;

    targets)

        curl -fsS \
            http://127.0.0.1:9090/api/v1/targets |
            python3 -c '
import json
import sys

data = json.load(sys.stdin)

for target in data["data"]["activeTargets"]:
    print(
        target["labels"].get("job"),
        target["labels"].get("instance"),
        target["health"],
        target.get("lastError", ""),
    )
'

        ;;

    query)

        expression="${2:?Informe uma expressão PromQL}"

        curl -fsSG \
            http://127.0.0.1:9090/api/v1/query \
            --data-urlencode "query=$expression" |
            python3 -m json.tool

        ;;

    alerts)

        curl -fsS \
            http://127.0.0.1:9090/api/v1/alerts |
            python3 -m json.tool

        ;;

    health)

        echo "Prometheus"

        curl -fsS \
            http://127.0.0.1:9090/-/ready

        echo

        echo "Grafana"

        curl -fsS \
            http://127.0.0.1:3000/api/health

        echo

        echo "Jaeger"

        curl -fsS \
            http://127.0.0.1:16686/api/v3/services

        echo

        echo "API"

        "${dc[@]}" exec -T backend \
            wget -qO- \
            http://127.0.0.1:8080/actuator/health

        echo

        echo "Notification Service"

        containers=$("${dc[@]}" ps --status running -q notification-service)
        if [[ -z "$containers" ]]; then
            echo "ERRO: nenhuma instância de notification-service em execução." >&2
            exit 1
        fi

        failed=0

        while IFS= read -r container; do
            echo "Container: $container"

            if ! docker exec "$container" wget -qO- \
                http://127.0.0.1:8092/actuator/health |
                python3 -c 'import json, sys
data = json.load(sys.stdin)
print(json.dumps(data))
sys.exit(0 if data.get("status") == "UP" else 1)'
            then
                echo "ERRO: health check falhou em $container." >&2
                failed=1
            fi

        done <<< "$containers"

        exit "$failed"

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

        for attempt in {1..45}; do

            if "${dc[@]}" exec -T rabbitmq \
                rabbitmq-diagnostics -q ping \
                > /dev/null 2>&1; then

                enable_rabbit_metrics

                exit 0

            fi

            sleep 2

        done

        echo "RabbitMQ não respondeu no prazo."
        exit 1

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