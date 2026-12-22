#!/usr/bin/env python3

import csv
import json
import math
import re
import sys

from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import urlopen


PROMETHEUS = "http://127.0.0.1:9090/api/v1/query"
ROOT = Path(__file__).resolve().parent
RESULTS = ROOT / "results"

QUERIES = {
    "api_instances":
        'sum(up{job="conectatea-api"}) or vector(0)',

    "worker_instances":
        'sum(up{job="notification-service"}) or vector(0)',

    "rabbitmq_up":
        'max(up{job="rabbitmq"}) or vector(0)',

    "outbox_pending":
        'max(conectatea_outbox_events{status="PENDING"})',

    "outbox_sent":
        'max(conectatea_outbox_events{status="SENT"})',

    "outbox_dead":
        'max(conectatea_outbox_events{status="DEAD"})',

    "inbox_pending":
        'max(conectatea_inbox_events{status="PENDING"})',

    "inbox_processing":
        'max(conectatea_inbox_events{status="PROCESSING"})',

    "inbox_sent":
        'max(conectatea_inbox_events{status="SENT"})',

    "inbox_dead":
        'max(conectatea_inbox_events{status="DEAD"})',

    "inbox_unreported":
        'max(conectatea_inbox_unreported)',

    "inbox_retries":
        'max(conectatea_inbox_retries)',

    "outbox_retries":
        'max(conectatea_outbox_publish_retries)',

    "queue_ready":
        'max(rabbitmq_queue_messages_ready'
        '{queue="conectatea.invitation.queue"})',

    "dlq_ready":
        'max(rabbitmq_queue_messages_ready'
        '{queue="conectatea.invitation.dlq"})',

    "api_heap_bytes":
        'sum(jvm_memory_used_bytes'
        '{job="conectatea-api",area="heap"})',

    "worker_heap_bytes":
        'sum(jvm_memory_used_bytes'
        '{job="notification-service",area="heap"})',

    "api_cpu_percent":
        '100 * avg(process_cpu_usage'
        '{job="conectatea-api"})',

    "worker_cpu_percent_sum":
        '100 * sum(process_cpu_usage'
        '{job="notification-service"})',

    "api_invitation_p95_ms":
        '1000 * histogram_quantile(0.95, '
        'sum by (le) (rate('
        'http_server_requests_seconds_bucket'
        '{job="conectatea-api",'
        'uri="/api/invitations",method="POST"}[2m])))',

    "outbox_collection":
        'min(conectatea_outbox_collection_success)',

    "inbox_collection":
        'min(conectatea_inbox_collection_success)',
}


def query(expression, timestamp):
    parameters = urlencode({
        "query": expression,
        "time": timestamp,
    })

    url = f"{PROMETHEUS}?{parameters}"

    with urlopen(url, timeout=5) as response:
        document = json.load(response)

    if document.get("status") != "success":
        raise RuntimeError("Prometheus query failed")

    result = document["data"]["result"]

    if not result:
        return ""

    if len(result) != 1:
        raise RuntimeError("Expected one aggregated result")

    value = float(result[0]["value"][1])

    if not math.isfinite(value):
        return ""

    return round(value, 6)


def main():
    scenario = sys.argv[1] if len(sys.argv) > 1 else "baseline"

    if not re.fullmatch(r"[a-zA-Z0-9_-]{1,60}", scenario):
        raise ValueError("Invalid scenario name")

    RESULTS.mkdir(
        parents=True,
        exist_ok=True,
    )

    now = datetime.now(timezone.utc)

    filename = RESULTS / (
        f"{scenario}-"
        f"{now.strftime('%Y%m%d-%H%M%S-%f')}.csv"
    )

    row = {
        "timestamp_utc": now.isoformat(),
        "scenario": scenario,
    }

    for name, expression in QUERIES.items():

        row[name] = query(
            expression,
            now.timestamp(),
        )

    with filename.open(
        "w",
        encoding="utf-8",
        newline="",
    ) as output:

        writer = csv.DictWriter(
            output,
            fieldnames=list(row),
        )

        writer.writeheader()
        writer.writerow(row)

    print(filename)

    for name, value in row.items():
        print(f"{name}: {value}")


if __name__ == "__main__":
    main()