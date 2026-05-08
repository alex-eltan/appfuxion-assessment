# AppFuxion Assessment — Campaign Notification Service

A multi-tenant Spring Boot service that ingests a recipient list via CSV and dispatches simulated notifications (EMAIL / SMS / PUSH) through a background worker. Built for the AppFuxion technical assessment.

## Tech stack

- Java 21
- Spring Boot 4.0.6 (Web, Data JPA, Validation, Actuator)
- MySQL 8 + Flyway for production schema
- H2 (test scope)
- OpenCSV 5.9 for parsing
- Lombok
- Maven (wrapper included)

## Domain model

| Entity            | Purpose                                                          |
| ----------------- | ---------------------------------------------------------------- |
| `Tenant`          | Tenant isolation root                                            |
| `Campaign`        | A send-out: name, channel, template, status, counters            |
| `Recipient`       | A single addressee within a campaign (email / phone)             |
| `NotificationJob` | One pending/processing/sent/failed dispatch attempt per recipient |
| `DeliveryLog`     | Per-attempt audit row (provider id, latency, error)              |

Status flows:

- `CampaignStatus`: `PENDING → RUNNING → COMPLETED | FAILED`
- `NotificationStatus`: `PENDING → PROCESSING → SENT | FAILED`
- `Channel`: `EMAIL | SMS | PUSH`

## API

Base path: `/campaigns`

### `POST /campaigns`

Create a campaign and enqueue jobs. `multipart/form-data`.

| Field             | Type           | Required | Notes                                      |
| ----------------- | -------------- | -------- | ------------------------------------------ |
| `tenantId`        | string         | yes      | Existing tenant UUID                       |
| `name`            | string         | yes      |                                            |
| `channel`         | enum           | yes      | `EMAIL`, `SMS`, `PUSH`                     |
| `messageTemplate` | string         | yes      |                                            |
| `file`            | file           | yes      | CSV: `recipientId,email,phone` (header row)|
| `scheduledAt`     | ISO date-time  | no       | If absent or in the past, runs immediately |

Response: `202 Accepted` with the created `CampaignResponse`.

### `GET /campaigns?tenantId=...&status=...&channel=...&search=...&page=0&size=20`

Paged list, newest first. `size` capped at 100.

### `GET /campaigns/{id}?tenantId=...`

Single campaign by id.

## CSV format

```csv
recipientId,email,phone
1001,jane@example.com,+15555550100
1002,,+15555550101
1003,bob@example.com,
```

Rules: `recipientId` is required; at least one of `email` / `phone` must be present per row.

## Configuration (`application.properties`)

Key properties:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/appfuxion_assessment
spring.datasource.username=root
spring.datasource.password=root123

spring.servlet.multipart.max-file-size=100MB
spring.servlet.multipart.max-request-size=100MB

# Worker pool
notification.worker.core-pool-size=5
notification.worker.max-pool-size=10
notification.worker.queue-capacity=500
notification.worker.batch-size=100

# Provider simulation
notification.provider.failure-rate=0.20
notification.provider.min-latency-ms=50
notification.provider.max-latency-ms=200

# Flyway
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
```

## Build & run

Prerequisites: JDK 21, MySQL 8 reachable at `localhost:3306` with database `appfuxion_assessment`.

```bash
# Build & test
./mvnw clean install

# Run
./mvnw spring-boot:run
```

Health check: `GET http://localhost:8080/actuator/health`.

## Sample request (Postman / curl)

```bash
curl -X POST http://localhost:8080/campaigns \
  -F "tenantId=11111111-1111-1111-1111-111111111111" \
  -F "name=Spring Promo" \
  -F "channel=EMAIL" \
  -F "messageTemplate=Hello {{name}}" \
  -F "file=@recipients.csv"
```
