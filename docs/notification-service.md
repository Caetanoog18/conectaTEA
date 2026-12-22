# Notification Service

## Overview

ConectaTEA includes an independent notification service responsible
for asynchronous invitation email delivery.

The service has its own Spring Boot application, PostgreSQL database,
Flyway migrations and deployment lifecycle.

## Architecture

The main API creates invitations and persists transactional outbox
events.

RabbitMQ transports versioned invitation events to the notification
service.

The notification service stores incoming events in a transactional
inbox before processing delivery.

## Event contract

```json
{
  "eventId": "550e8400-e29b-41d4-a716-446655440000",
  "version": 1
}
```

Invitation tokens and recipient addresses are excluded from the
RabbitMQ event.

## Internal communication

The notification service requests temporary delivery information
through an internal HTTPS endpoint protected by mutual TLS.

The main API retains responsibility for invitation validation,
authorization and token protection.

The result of each completed delivery is reported separately to
the main API.

## Persistence

The notification database contains the notification_inbox table.

The event identifier is the primary key and prevents duplicate
event registration.

Processing reservations use PostgreSQL row locking and expiration
timestamps.

## Delivery states

- PENDING
- PROCESSING
- SENT
- DEAD
- CANCELLED

## Failure handling

SMTP failures are retried using exponential backoff.

The default configuration allows five delivery attempts.

Failed delivery reports are retried independently.

Expired processing reservations can be acquired by another worker.

The main API publishes exhausted delivery events to the dead-letter
queue through its transactional outbox.

## Delivery guarantees

The architecture supports at-least-once event delivery and
idempotent inbox registration.

SMTP delivery may be duplicated if a worker terminates after SMTP
acceptance and before the local result is committed.

## Local environment

Required configuration files:

- .env.messaging
- .env.notification

Generate development certificates:

```bash
bash ops/notifications/certificates.sh
```

Validate configuration:

```bash
bash ops/notifications/stack.sh check
```

Start the distributed environment:

```bash
bash ops/notifications/stack.sh up
```

Inspect services:

```bash
bash ops/notifications/stack.sh ps
bash ops/notifications/stack.sh health
bash ops/notifications/stack.sh queues
```

Scale notification workers:

```bash
bash ops/notifications/stack.sh scale 2
```

Stop the environment:

```bash
bash ops/notifications/stack.sh stop
```

## Automated tests

Main API:

```bash
./mvnw clean verify
```

Notification service:

```bash
./mvnw -f services/notification-service/pom.xml clean verify
```

## Experimental evaluation

The experimental environment supports:

- HTTP response latency measurements
- Notification completion latency measurements
- Delivery throughput measurements
- Horizontal scaling
- RabbitMQ interruption
- SMTP interruption
- API interruption
- Worker interruption
- Processing reservation recovery

## Operational limitations

The local environment uses development certificates and a shared
experimental RabbitMQ account.

Production deployment requires certificate lifecycle management,
dedicated broker permissions, monitoring, retention policies and
an operational procedure for failed notifications.