# Distributed Observability

## Overview

ConectaTEA includes an experimental observability environment
for monitoring the main API, notification microservice,
RabbitMQ and asynchronous invitation delivery.

The environment supports the collection of operational
metrics, application metrics and distributed traces.

## Components

| Component | Responsibility |
|---|---|
| Spring Boot Actuator | Application health |
| Micrometer | Application metrics |
| Prometheus | Metrics collection and storage |
| Grafana | Dashboards |
| RabbitMQ Prometheus Plugin | Queue monitoring |
| OpenTelemetry Java Agent | Automatic tracing |
| Jaeger | Trace visualization |

## Architecture

The main API and notification service expose dedicated
Prometheus metrics endpoints on internal port 9404.

Prometheus discovers application instances through Docker DNS.

RabbitMQ exposes per-object metrics on internal port 15692.

OpenTelemetry agents export trace data to Jaeger through
OTLP HTTP.

Each application collects business metrics from its own
PostgreSQL database.

## Prerequisites

- Java 21 or compatible JDK
- Docker
- Docker Compose
- Python 3
- OpenSSL
- curl
- Local notification certificates
- Existing messaging and notification environment files

## Local configuration

The required environment files are:

- `.env.messaging`
- `.env.notification`
- `.env.observability`

Configuration files containing credentials must remain
outside version control.

Create the Grafana configuration when it does not exist.

```bash
(
    umask 077

    if [ ! -e .env.observability ]; then
        printf 'GRAFANA_ADMIN_USER=admin\n' \
            > .env.observability

        printf 'GRAFANA_ADMIN_PASSWORD=%s\n' \
            "$(openssl rand -hex 24)" \
            >> .env.observability
    fi
)
```

## Setup

Install the instrumentation agent.

```bash
bash ops/observability/install-agent.sh
```

Generate the dashboard.

```bash
python3 ops/observability/generate-dashboard.py
```

Validate the configuration.

```bash
bash ops/observability/stack.sh check
```

Download the monitoring images.

```bash
bash ops/observability/stack.sh pull
```

Start the experimental environment.

```bash
bash ops/observability/stack.sh up
```

## Local endpoints

| Service | URL |
|---|---|
| Frontend | http://localhost:8091 |
| Mailpit | http://localhost:8026 |
| RabbitMQ | http://localhost:15672 |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |
| Jaeger | http://localhost:16686 |

## Operational commands

```bash
bash ops/observability/stack.sh ps
bash ops/observability/stack.sh health
bash ops/observability/stack.sh targets
bash ops/observability/stack.sh queues
bash ops/observability/stack.sh alerts
bash ops/observability/stack.sh validate-prometheus
```

Scale the notification service.

```bash
bash ops/observability/stack.sh scale 2
```

Restore a single replica.

```bash
bash ops/observability/stack.sh scale 1
```

Stop the environment.

```bash
bash ops/observability/stack.sh stop
```

## Business metrics

### Main API

- `conectatea_outbox_events`
- `conectatea_outbox_oldest_pending_seconds`
- `conectatea_outbox_publish_retries`
- `conectatea_outbox_collection_success`
- `conectatea_outbox_collection_timestamp_seconds`

### Notification service

- `conectatea_inbox_events`
- `conectatea_inbox_oldest_pending_seconds`
- `conectatea_inbox_retries`
- `conectatea_inbox_unreported`
- `conectatea_inbox_expired_reservations`
- `conectatea_inbox_collection_success`
- `conectatea_inbox_collection_timestamp_seconds`

Database-backed gauges represent the current persisted state.

Replicas sharing a database report the same business
state. Dashboard aggregation uses maximum values to
avoid counting the same events multiple times.

## Application metrics

The environment collects JVM memory, CPU utilization,
HTTP request duration, HTTP status codes, database
connection pool utilization and garbage collection metrics.

## Tracing

The OpenTelemetry Java Agent provides automatic
instrumentation for supported libraries.

Persistent outbox and inbox boundaries can interrupt
automatic trace propagation.

The shared event identifier supports correlation of
persisted processing stages across both databases.

## Experimental evaluation

The environment supports experiments involving:

- Normal operation
- Horizontal scaling
- Notification worker interruption
- SMTP interruption
- RabbitMQ interruption
- Main API interruption
- Instrumentation overhead
- Queue backlog and recovery

Generate an experimental snapshot.

```bash
python3 performance/observability/snapshot.py baseline
```

Snapshots are stored under:

```text
performance/observability/results/
```

Raw local results are excluded from version control.

## Availability alerts

Prometheus evaluates alert conditions for application
availability, queue backlog, delivery delays, expired
reservations, unreported results and collection failures.

Alert thresholds are experimental and require calibration.

External alert delivery is outside the scope of this
environment.

## Privacy

Business metric labels must exclude:

- Personal identifiers
- Email addresses
- Invitation tokens
- Authentication credentials
- Session identifiers

The experimental environment must use synthetic data.

Trace attributes must be inspected before exporting
or publishing screenshots.

## Limitations

Prometheus retains local metrics for a limited period.

Jaeger uses temporary storage.

Automatic tracing does not guarantee uninterrupted
trace propagation across persistent asynchronous boundaries.

Database polling introduces additional workload.

Experimental results depend on hardware, workload,
sampling configuration and application warm-up.

Production deployment requires additional hardening,
access control, telemetry filtering, capacity planning
and retention policies.