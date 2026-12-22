#!/usr/bin/env python3

import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]

OUTPUT = (
    ROOT
    / "observability"
    / "grafana"
    / "dashboards"
    / "conectatea.json"
)

DATASOURCE = {
    "type": "prometheus",
    "uid": "conectatea-prometheus",
}

panels = []


def add_panel(
    title,
    expression,
    legend,
    unit="short",
    kind="timeseries",
    width=12,
    height=8,
):
    index = len(panels)

    if width != 12:
        raise ValueError("Expected a two-column dashboard")

    panel = {
        "id": index + 1,
        "title": title,
        "type": kind,
        "datasource": DATASOURCE,
        "gridPos": {
            "x": (index % 2) * width,
            "y": (index // 2) * height,
            "w": width,
            "h": height,
        },
        "targets": [
            {
                "refId": "A",
                "expr": expression,
                "legendFormat": legend,
                "datasource": DATASOURCE,
                "range": True,
                "instant": False,
            }
        ],
        "fieldConfig": {
            "defaults": {
                "unit": unit,
                "decimals": 2,
                "color": {
                    "mode": "palette-classic"
                },
            },
            "overrides": [],
        },
        "options": {
            "legend": {
                "displayMode": "table",
                "placement": "bottom",
                "showLegend": True,
                "calcs": [
                    "lastNotNull",
                    "mean",
                    "max",
                ],
            },
            "tooltip": {
                "mode": "multi",
                "sort": "desc",
            },
        },
    }

    if kind == "stat":
        panel["options"] = {
            "reduceOptions": {
                "calcs": ["lastNotNull"],
                "fields": "",
                "values": False,
            },
            "orientation": "auto",
            "textMode": "auto",
            "colorMode": "value",
            "graphMode": "area",
        }

    panels.append(panel)


add_panel(
    "API — instâncias monitoradas",
    'sum(up{job="conectatea-api"}) or vector(0)',
    "API",
    kind="stat",
)

add_panel(
    "Notification Service — réplicas monitoradas",
    'sum(up{job="notification-service"}) or vector(0)',
    "Réplicas",
    kind="stat",
)

add_panel(
    "API — requisições de convite por segundo",
    'sum(rate(http_server_requests_seconds_count'
    '{job="conectatea-api",uri="/api/invitations",'
    'method="POST"}[1m]))',
    "Requisições",
    "reqps",
)

add_panel(
    "API — latência P95 dos convites",
    'histogram_quantile(0.95, sum by (le) '
    '(rate(http_server_requests_seconds_bucket'
    '{job="conectatea-api",uri="/api/invitations",'
    'method="POST"}[2m]))) * 1000',
    "P95",
    "ms",
)

add_panel(
    "API — latência média dos convites",
    '1000 * sum(rate(http_server_requests_seconds_sum'
    '{job="conectatea-api",uri="/api/invitations",'
    'method="POST"}[1m])) / '
    'sum(rate(http_server_requests_seconds_count'
    '{job="conectatea-api",uri="/api/invitations",'
    'method="POST"}[1m]))',
    "Média",
    "ms",
)

add_panel(
    "API — respostas por status HTTP",
    'sum by (status) (rate(http_server_requests_seconds_count'
    '{job="conectatea-api",uri="/api/invitations"}[1m]))',
    "HTTP {{status}}",
    "reqps",
)

add_panel(
    "Outbox — eventos por estado",
    "max by (status) (conectatea_outbox_events)",
    "{{status}}",
)

add_panel(
    "Inbox — eventos por estado",
    "max by (status) (conectatea_inbox_events)",
    "{{status}}",
)

add_panel(
    "Outbox — pendência mais antiga",
    "max(conectatea_outbox_oldest_pending_seconds)",
    "Tempo pendente",
    "s",
)

add_panel(
    "Inbox — pendência mais antiga",
    "max(conectatea_inbox_oldest_pending_seconds)",
    "Tempo pendente",
    "s",
)

add_panel(
    "RabbitMQ — mensagens disponíveis",
    'max by (queue) (rabbitmq_queue_messages_ready'
    '{queue=~"conectatea[.]invitation[.].*"})',
    "{{queue}}",
)

add_panel(
    "RabbitMQ — mensagens sem confirmação",
    'max by (queue) (rabbitmq_queue_messages_unacked'
    '{queue=~"conectatea[.]invitation[.].*"})',
    "{{queue}}",
)

add_panel(
    "RabbitMQ — mensagens na DLQ",
    'max(rabbitmq_queue_messages_ready'
    '{queue="conectatea.invitation.dlq"})',
    "DLQ",
)

add_panel(
    "RabbitMQ — consumidores",
    'max by (queue) (rabbitmq_queue_consumers'
    '{queue="conectatea.invitation.queue"})',
    "{{queue}}",
)

add_panel(
    "Outbox — republicações acumuladas",
    "max(conectatea_outbox_publish_retries)",
    "Republicações",
)

add_panel(
    "Inbox — tentativas adicionais acumuladas",
    "max(conectatea_inbox_retries)",
    "Tentativas",
)

add_panel(
    "Inbox — resultados sem confirmação",
    "max(conectatea_inbox_unreported)",
    "Aguardando API",
)

add_panel(
    "Inbox — reservas expiradas",
    "max(conectatea_inbox_expired_reservations)",
    "Reservas",
)

add_panel(
    "JVM — memória Heap utilizada",
    'sum by (job, instance) (jvm_memory_used_bytes'
    '{area="heap"})',
    "{{job}} — {{instance}}",
    "bytes",
)

add_panel(
    "JVM — threads ativas",
    "jvm_threads_live_threads",
    "{{job}} — {{instance}}",
)

add_panel(
    "Processo — utilização de CPU",
    "process_cpu_usage * 100",
    "{{job}} — {{instance}}",
    "percent",
)

add_panel(
    "JVM — tempo em Garbage Collection",
    "sum by (job, instance) "
    "(rate(jvm_gc_pause_seconds_sum[2m]))",
    "{{job}} — {{instance}}",
    "s",
)

add_panel(
    "PostgreSQL — conexões ativas",
    "hikaricp_connections_active",
    "{{job}} — {{instance}}",
)

add_panel(
    "PostgreSQL — conexões aguardando",
    "hikaricp_connections_pending",
    "{{job}} — {{instance}}",
)

add_panel(
    "Outbox — saúde da coleta",
    "conectatea_outbox_collection_success",
    "{{instance}}",
)

add_panel(
    "Inbox — saúde da coleta",
    "conectatea_inbox_collection_success",
    "{{instance}}",
)

dashboard = {
    "id": None,
    "uid": "conectatea-distributed",
    "title": "ConectaTEA — Observabilidade distribuída",
    "tags": [
        "conectatea",
        "tcc",
        "observability",
        "microservices",
    ],
    "timezone": "browser",
    "schemaVersion": 39,
    "version": 1,
    "refresh": "5s",
    "editable": False,
    "time": {
        "from": "now-15m",
        "to": "now",
    },
    "panels": panels,
    "templating": {
        "list": [],
    },
    "annotations": {
        "list": [],
    },
}

OUTPUT.parent.mkdir(
    parents=True,
    exist_ok=True,
)

OUTPUT.write_text(
    json.dumps(
        dashboard,
        ensure_ascii=False,
        indent=2,
    ) + "\n",
    encoding="utf-8",
)

print(f"Dashboard criado em {OUTPUT}")
print(f"Total de painéis: {len(panels)}")