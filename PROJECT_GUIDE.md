# TicketApp: Complete Project and Demonstration Guide

This guide explains the TicketApp BookMyShow-lite project from its Maven and Spring Boot structure through local development, Docker Compose, Minikube deployment, security, resilience, and the live demonstration. It describes the implementation in this repository; it is not a claim that the lab has production-grade payment, email, or security features.

## Contents

1. [Project at a glance](#1-project-at-a-glance)
2. [Architecture and request flows](#2-architecture-and-request-flows)
3. [Repository map](#3-repository-map)
4. [Spring Boot and Maven concepts used](#4-spring-boot-and-maven-concepts-used)
5. [Each service and its database](#5-each-service-and-its-database)
6. [HTTP API reference](#6-http-api-reference)
7. [Data ownership and migrations](#7-data-ownership-and-migrations)
8. [Security model](#8-security-model)
9. [Configuration and secrets](#9-configuration-and-secrets)
10. [Build and test](#10-build-and-test)
11. [Run with Docker Compose](#11-run-with-docker-compose)
12. [Deploy to Minikube](#12-deploy-to-minikube)
13. [Use the frontend from a phone](#13-use-the-frontend-from-a-phone)
14. [Demonstration runbooks](#14-demonstration-runbooks)
15. [Logs, health, and troubleshooting](#15-logs-health-and-troubleshooting)
16. [Design trade-offs and known limitations](#16-design-trade-offs-and-known-limitations)
17. [Project-defense questions and answers](#17-project-defense-questions-and-answers)
18. [How to recreate the project from an empty repository](#18-how-to-recreate-the-project-from-an-empty-repository)
19. [Glossary](#19-glossary)

## 1. Project at a glance

TicketApp is a small, working ticket-booking application. A person can register or sign in, browse seeded events and shows, select available seats, create a booking, and view their bookings and notifications.

The backend is split into five Java services. Each service runs as its own Spring Boot application and has a narrowly defined responsibility. A React frontend is served by Nginx. The services use HTTP for request/response work and RabbitMQ for the asynchronous booking-confirmation event.

| Area | Technology | Why it is used |
|---|---|---|
| Backend language | Java 17 | Stable LTS runtime and a common enterprise Java baseline |
| Application framework | Spring Boot 3.3.5 | Embedded server, dependency injection, configuration, validation, and Actuator |
| Multi-module build | Maven | One parent build manages the five Java modules and shared versions |
| API gateway | Spring Cloud Gateway | Single browser-facing API entry point and JWT enforcement |
| Relational storage | PostgreSQL 16 | Separate transactional data stores for users, events/seats, and bookings |
| Document storage | MongoDB 7 | Stores notification records independently of the booking database |
| Synchronous service call | Spring Cloud OpenFeign | Booking service asks event service to lock and confirm seats |
| Resilience | Resilience4j | Time limit and circuit breaker around the event-service call |
| Asynchronous messaging | RabbitMQ 3 | Delivers booking-confirmation events without making notification delivery part of the HTTP booking response |
| Frontend | React 18, TypeScript, Vite | Small browser app with typed API responses and a fast development server |
| Local containers | Docker Compose | Starts the complete stack with service-name DNS and health checks |
| Cluster deployment | Kubernetes on Minikube | Deployments, Services, StatefulSets, persistent claims, probes, and resource limits |

### Rubric mapping

| Requirement | Where it is implemented |
|---|---|
| All services on Minikube | [Kubernetes manifests](./k8s/) and [deploy.sh](./deploy.sh) |
| Separate databases per service | Three PostgreSQL StatefulSets and one MongoDB StatefulSet in [data.yaml](./k8s/data.yaml) |
| Synchronous and asynchronous communication | OpenFeign seat call and RabbitMQ `BookingConfirmed` event |
| Resilience demonstration | Resilience4j fallback in booking service and [resilience-demo.ps1](./scripts/resilience-demo.ps1) |
| Authentication at the gateway | `JwtAuthenticationFilter` in the gateway; `/auth/**` is the public exception |
| Working UI | React app served by Nginx; `/api` is proxied to the gateway |

## 2. Architecture and request flows

```mermaid
flowchart LR
  Browser[Browser or phone] -->|same-origin /api| Frontend[React app + Nginx]
  Frontend -->|strips /api prefix| Gateway[API Gateway :8080]
  Gateway -->|public /auth routes| User[User Service :8081]
  Gateway -->|JWT validated; X-User-Id set| Event[Event Service :8082]
  Gateway --> Booking[Booking Service :8083]
  Gateway --> Notify[Notification Service :8084]
  User --> UserDB[(users_db - PostgreSQL)]
  Event --> EventDB[(events_db - PostgreSQL)]
  Booking --> BookingDB[(bookings_db - PostgreSQL)]
  Notify --> Mongo[(notifications_db - MongoDB)]
  Booking -->|OpenFeign: lock then confirm| Event
  Booking -->|persistent BookingConfirmed message| Rabbit[(RabbitMQ durable queue)]
  Rabbit -->|asynchronous consumer| Notify
```

There is **no Eureka server**. Docker Compose resolves service names on its network. Kubernetes resolves Service names using cluster DNS, for example `http://event-service:8082`.

### Sign-up and login

1. The browser sends `POST /api/auth/register` or `POST /api/auth/login` to Nginx.
2. Nginx removes the `/api` prefix and forwards the request to the gateway.
3. The gateway deliberately allows `/auth/**` without a token and routes it to user service.
4. User service normalizes the email, hashes registration passwords with BCrypt, and stores the account in its PostgreSQL database.
5. On successful registration or login, user service signs a JWT. Its subject is the user's numeric ID; the token also contains the email and expiration time.
6. The frontend stores the access token in browser `localStorage` and attaches it as `Authorization: Bearer ...` to later API requests.

### Browse events and seats

1. The browser requests `/api/events` with its bearer token.
2. The gateway verifies the JWT, removes any client-supplied `X-User-Id`, then sets `X-User-Id` from the signed token subject.
3. The gateway routes the request to event service.
4. Event service returns events, shows, and current seat availability from its own PostgreSQL database.

### Book a seat

1. The browser sends `POST /api/bookings` with `showId` and one or more `seatIds`.
2. The gateway validates the JWT and injects `X-User-Id`.
3. Booking service creates a booking record initially marked `PENDING_SEAT_CHECK`.
4. Booking service calls event service synchronously through OpenFeign to lock the seats for that booking.
5. Event service checks the show and seat IDs, refuses seats locked by another booking or already booked, and places a successful lock with a 10-minute expiry.
6. Booking service asks event service to confirm the lock. Event service changes those seats to `BOOKED`.
7. Booking service changes its own record to `CONFIRMED`, saves it, and publishes a `BookingConfirmed` message to RabbitMQ.
8. Notification service consumes the message, stores a MongoDB notification, and logs a fake email message.
9. The frontend displays the booking result and refreshes the account's bookings and notifications. Since the notification is asynchronous, it may arrive a moment after the booking response.

```mermaid
sequenceDiagram
  participant B as Browser
  participant G as API Gateway
  participant K as Booking Service
  participant E as Event Service
  participant R as RabbitMQ
  participant N as Notification Service
  participant M as MongoDB
  B->>G: POST /bookings + Bearer JWT
  G->>G: Verify token; set X-User-Id
  G->>K: POST /bookings + trusted user ID
  K->>K: Save PENDING_SEAT_CHECK
  K->>E: POST seat lock (OpenFeign)
  E-->>K: Lock result
  K->>E: POST seat confirm (if locked)
  E-->>K: Confirmed
  K->>K: Save CONFIRMED booking
  K->>R: Persistent BookingConfirmed event
  K-->>G: Booking response
  G-->>B: Booking response
  R-->>N: Deliver event
  N->>M: Save notification
  N->>N: Log fake email
```

### Event-service failure

If event service is unavailable, the booking call is protected by a Resilience4j time limiter and circuit breaker. The fallback returns an unsuccessful seat-lock result. The already-created booking remains `PENDING_SEAT_CHECK`; it is not published as a confirmed event. Login and endpoints backed by other services can still respond while event service is down. The frontend's event-browsing calls themselves need event service and will not work during that outage.

### Notification consumer is down

The exchange and queue are durable, and the publisher marks messages persistent. If notification service is stopped while RabbitMQ is healthy, a confirmed event waits in the queue and is consumed when notification service comes back. RabbitMQ itself also has a persistent volume in Kubernetes. This is durable broker delivery, not a distributed database transaction.

## 3. Repository map

```text
Project-2/
|-- pom.xml                         Parent Maven build and shared versions
|-- docker-compose.yml              Local complete stack
|-- deploy.sh                       Build/load images and deploy to Minikube
|-- README.md                       Short setup overview
|-- PROJECT_GUIDE.md                This detailed learning and demo guide
|-- api-gateway/                    Spring Cloud Gateway and JWT filter
|-- user-service/                   Registration, login, JWT issuance, users DB
|-- event-service/                  Events, shows, seats, locks, event DB
|-- booking-service/                Bookings, Feign, Resilience4j, publisher
|-- notification-service/           Rabbit consumer, Mongo records, read API
|-- frontend/                       React + TypeScript + Vite + Nginx
|-- k8s/
|   |-- namespace.yaml              ticketapp namespace
|   |-- configmap.yaml              Non-secret service configuration
|   |-- data.yaml                   Databases, RabbitMQ, PVC templates
|   `-- apps.yaml                   App Deployments and Services
`-- scripts/
    |-- init-dev-env.ps1            Creates local random credentials in .env
    |-- e2e.ps1                     Register -> login -> book -> notification
    `-- resilience-demo.ps1         Scale event service down/up and demonstrate fallback
```

Each Java module follows the package root `com.ticketapp.<service>`. Typical Spring layers are:

| Layer | Example responsibility |
|---|---|
| Application class | Starts Spring Boot and enables required integration features |
| Controller | Maps an HTTP path and request to a service method |
| Service | Implements business rules and coordinates repositories/clients |
| Repository | Spring Data interface for database access |
| Entity/document | Persistence model for one service's data |
| Request/response record | Validated API or cross-service data shape |
| Exception handler | Converts known exceptions and validation errors into HTTP responses |
| `application.yml` | Ports, environment variables, persistence, resilience, and Actuator configuration |

## 4. Spring Boot and Maven concepts used

### Maven multi-module build

The root [pom.xml](./pom.xml) is a Maven parent with `pom` packaging. It declares the five Java modules and centralizes:

- Spring Boot parent version `3.3.5`
- Java version `17`
- Spring Cloud BOM `2023.0.3`
- JJWT version `0.12.6`
- Resilience4j version `2.2.0`

The Spring Boot parent supplies common plugin and dependency defaults. The Spring Cloud BOM aligns Spring Cloud libraries such as Gateway and OpenFeign. Each module has its own POM so a service can declare only the integrations it needs. `-pl <module> -am` selects a module and also builds required reactor modules.

### Spring Boot mechanisms in this project

- `@SpringBootApplication` starts auto-configuration and component scanning.
- Constructor injection supplies services, repositories, clients, and publishers. This makes dependencies explicit and testable.
- `@RestController` maps Java methods to HTTP endpoints and serializes responses as JSON.
- `@Service` marks business-logic components.
- Spring Data `JpaRepository` / `MongoRepository` provide persistence operations and derived queries.
- `@Entity` maps Java classes to relational tables; `@Document` maps a class to a Mongo collection.
- `@Valid` runs Jakarta Bean Validation constraints on request records before business logic.
- `@Transactional` groups related event/seat database changes into a transaction.
- `@RestControllerAdvice` maps validation and known HTTP exceptions to JSON error responses.
- Flyway applies versioned SQL migrations when a service starts. Hibernate is configured with `ddl-auto: validate`, so it checks the schema rather than silently creating it.
- Actuator exposes health and info endpoints. Kubernetes probes use the liveness/readiness health groups.

The gateway uses Spring Cloud Gateway's reactive stack. The four business services use Spring MVC and an embedded servlet server.

## 5. Each service and its database

### API Gateway

- **Port:** 8080
- **Framework:** Spring Cloud Gateway, Actuator, JJWT
- **Main code:** [JwtAuthenticationFilter.java](./api-gateway/src/main/java/com/ticketapp/apigateway/security/JwtAuthenticationFilter.java), [application.yml](./api-gateway/src/main/resources/application.yml)
- **Purpose:** The single API entry point, route selection, and JWT enforcement.
- **Routes:** `/auth/**` -> user service; `/events/**` and `/shows/**` -> event service; `/bookings/**` -> booking service; `/notifications/**` -> notification service.
- **Identity propagation:** After validating a token, it removes a request's incoming `X-User-Id` and replaces it with the signed JWT subject.
- **Important:** It validates the JWT locally using the same HMAC secret as user service. It does not call user service for each request and it does not use Eureka.

### User Service

- **Port:** 8081
- **Database:** `users_db` in its own PostgreSQL instance
- **Main code:** [AuthController.java](./user-service/src/main/java/com/ticketapp/userservice/auth/AuthController.java), [AuthService.java](./user-service/src/main/java/com/ticketapp/userservice/auth/AuthService.java), [JwtService.java](./user-service/src/main/java/com/ticketapp/userservice/auth/JwtService.java), [SecurityConfig.java](./user-service/src/main/java/com/ticketapp/userservice/config/SecurityConfig.java)
- **Purpose:** Register accounts, verify passwords, and issue bearer tokens.
- **Password storage:** BCrypt hash only; the raw password is not stored.
- **Email:** Trimmed and normalized to lowercase on registration; lookups are case-insensitive.
- **JWT:** HMAC-signed; subject is the numeric user ID; email is a claim; default lifetime is one hour.
- **Test:** `AuthFlowIntegrationTest` tests register-then-login and invalid-password behavior with H2 in PostgreSQL mode. The test signing key is generated randomly.

Spring Security in user service permits `/auth/**` and health endpoints. Application business routes are authenticated at the gateway; user service currently has no separate user-profile route.

### Event Service

- **Port:** 8082
- **Database:** `events_db` in its own PostgreSQL instance
- **Main code:** [EventController.java](./event-service/src/main/java/com/ticketapp/eventservice/api/EventController.java), [EventService.java](./event-service/src/main/java/com/ticketapp/eventservice/api/EventService.java), [SeatController.java](./event-service/src/main/java/com/ticketapp/eventservice/api/SeatController.java), [ShowSeat.java](./event-service/src/main/java/com/ticketapp/eventservice/seat/ShowSeat.java)
- **Purpose:** Event/show CRUD, seat availability, and booking-service seat lock/confirm/release operations.
- **Data:** An event has shows; a show has seats. The seed migration inserts two sample events, two shows, and twenty seats per show.
- **Seat states:** `AVAILABLE`, `LOCKED`, `BOOKED`.
- **Locking rules:** Rejects duplicate seat IDs, seats not belonging to the requested show, seats booked by another booking, and unexpired locks owned by another booking. A lock expires after 600 seconds. Repeating a lock/confirmation for the same booking is designed to be idempotent.
- **Concurrent update protection:** `ShowSeat` has a JPA `@Version` field for optimistic locking.
- **Transactions:** Show creation and seat lock/confirm/release methods are transactional.

### Booking Service

- **Port:** 8083
- **Database:** `bookings_db` in its own PostgreSQL instance
- **Main code:** [BookingController.java](./booking-service/src/main/java/com/ticketapp/bookingservice/booking/BookingController.java), [BookingService.java](./booking-service/src/main/java/com/ticketapp/bookingservice/booking/BookingService.java), [SeatLockService.java](./booking-service/src/main/java/com/ticketapp/bookingservice/booking/SeatLockService.java), [EventServiceClient.java](./booking-service/src/main/java/com/ticketapp/bookingservice/client/EventServiceClient.java)
- **Purpose:** Owns booking records and coordinates the seat reservation and confirmation process.
- **Identity:** The controller reads the trusted `X-User-Id` header supplied by the gateway. A user can only read a booking whose `userId` matches that header.
- **Statuses:** New bookings begin as `PENDING_SEAT_CHECK`; successful event-service confirmation changes them to `CONFIRMED`.
- **Synchronous call:** OpenFeign calls event service at `EVENT_SERVICE_URL`; Kubernetes configuration uses `http://event-service:8082`.
- **Resilience:** `SeatLockService` wraps the Feign operation with a Resilience4j circuit breaker and time limiter. Configuration uses a 2-second time limit, five-call sliding window, at least two calls before rate evaluation, 50% failure threshold, five-second open period, and one half-open probe. The fallback returns an unsuccessful result, leaving the booking pending.
- **Asynchronous call:** Once confirmed, booking service publishes `BookingConfirmed` to RabbitMQ.

### Notification Service

- **Port:** 8084
- **Database:** MongoDB database `notifications_db`
- **Main code:** [BookingConfirmedListener.java](./notification-service/src/main/java/com/ticketapp/notificationservice/messaging/BookingConfirmedListener.java), [NotificationMessagingConfig.java](./notification-service/src/main/java/com/ticketapp/notificationservice/messaging/NotificationMessagingConfig.java), [NotificationRecord.java](./notification-service/src/main/java/com/ticketapp/notificationservice/notification/NotificationRecord.java)
- **Purpose:** Consume confirmed-booking events, persist a notification, and provide a per-user read API.
- **Message handling:** Reads the JSON `BookingConfirmed` event, saves a Mongo document whose ID is the booking ID, then logs `Fake email sent ...`. The log is a demonstration; no real email provider is configured.
- **Idempotency:** Using the booking ID as the Mongo document ID means a redelivered event saves the same logical record rather than a new random-ID duplicate.
- **Acknowledgement:** Listener acknowledgement mode is `auto`; the listener must complete successfully before normal acknowledgement. Rejected messages are configured to be requeued.

### Frontend

- **Development:** React 18 + TypeScript + Vite; source in [App.tsx](./frontend/src/App.tsx).
- **Production container:** Node 22 builds static assets; Nginx serves them on port 80. The multi-stage build keeps Node and development dependencies out of the final image.
- **UI:** Register/login, event cards, shows, seat selection, book, booking history, notifications, and logout.
- **Token:** Stored in `localStorage` as `ticketapp.token`; attached as a bearer token by the shared `api()` function.
- **API proxy:** Browser calls use `/api/...`. Vite rewrites `/api` to the local gateway during development. Production Nginx strips `/api` and proxies to the in-cluster `api-gateway:8080`.
- **Why same-origin proxy:** The browser only needs the frontend origin; it does not need direct access to each backend or database and does not need separate CORS configuration for this setup.

## 6. HTTP API reference

Unless stated otherwise, application routes below require a bearer JWT when accessed through the gateway. The gateway adds `X-User-Id` for downstream services. Registration and login are public.

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/auth/register` | Register; returns a bearer token and user details |
| `POST` | `/auth/login` | Verify credentials; returns a bearer token |
| `GET` | `/events` | List events |
| `GET` | `/events/{eventId}` | Get an event |
| `POST` | `/events` | Create an event |
| `PUT` | `/events/{eventId}` | Update an event |
| `DELETE` | `/events/{eventId}` | Delete an event |
| `GET` | `/events/{eventId}/shows` | List an event's shows |
| `POST` | `/events/{eventId}/shows` | Create a show and generate its seats |
| `GET` | `/shows/{showId}/seats` | List seats and availability |
| `POST` | `/shows/{showId}/seats/lock` | Internal booking flow: lock seats for a booking |
| `POST` | `/shows/{showId}/seats/confirm` | Internal booking flow: confirm the lock |
| `DELETE` | `/shows/{showId}/seats/lock/{bookingId}` | Release seats held by that booking |
| `POST` | `/bookings` | Create a booking |
| `GET` | `/bookings/me` | List the caller's bookings |
| `GET` | `/bookings/{bookingId}` | Read a booking if it belongs to the caller |
| `GET` | `/notifications/me` | List the caller's notifications |

Request shape examples:

```json
{
  "email": "demo@example.test",
  "password": "replace-with-a-local-password",
  "name": "Demo User"
}
```

```json
{
  "showId": 1,
  "seatIds": [1]
}
```

Event service request records use Jakarta Validation. For example, event title and category cannot be blank; a show needs a venue and start time and accepts 1-200 seats; a booking needs a show ID and at least one seat ID. Known validation/status failures use JSON shaped like `{"error":"..."}`.

Event responses currently serialize JPA entities directly in some endpoints; write requests use separate request records. This is a lab implementation rather than a strict public API versioning layer.

## 7. Data ownership and migrations

Each service owns its schema/database. No service directly reads another service's database.

| Owner | Database | Main data |
|---|---|---|
| User service | PostgreSQL `users_db` | User ID, normalized email, BCrypt password hash, name, created timestamp |
| Event service | PostgreSQL `events_db` | Events, shows, seats, seat state, lock owner and expiry |
| Booking service | PostgreSQL `bookings_db` | Booking ID, user ID, show ID, status, timestamps, seat IDs |
| Notification service | MongoDB `notifications_db` | Notification documents keyed by booking ID |

Flyway SQL migrations are under each service's `src/main/resources/db/migration` directory:

- User service: `V1__create_users.sql`
- Event service: `V1__create_events_shows_seats.sql`, then `V2__seed_events_and_shows.sql`
- Booking service: `V1__create_bookings.sql`

Flyway records applied versions in its schema history table. On startup, Hibernate uses `ddl-auto: validate`: migrations create/change tables; Hibernate checks entity/schema compatibility. It does not automatically create a production schema.

In Kubernetes, each database is a StatefulSet with a headless Service and a `volumeClaimTemplates` PVC requesting 1 GiB. RabbitMQ and MongoDB also use StatefulSets and PVCs. The Minikube default StorageClass provisions these local claims.

## 8. Security model

1. Registration and login are the only application paths exempted from the gateway JWT filter.
2. User service stores passwords as BCrypt hashes and issues HMAC-signed JWTs.
3. Gateway verifies JWT signature and expiration using `JWT_SECRET_BASE64`.
4. Gateway takes the user ID from the signed token subject. It first removes any incoming `X-User-Id`, preventing a client from choosing another user's identity.
5. Booking and notification controllers use that gateway-injected user ID for user-scoped reads.
6. Kubernetes exposes the frontend and gateway Services as NodePorts; databases and business services are ClusterIP/internal services. The phone-access tunnel described later points only to the frontend, whose Nginx API proxy then talks to the internal gateway.

**Trust boundary:** Downstream services trust `X-User-Id`; they do not independently verify the JWT. Keep them on the private service network and do not expose them directly. The gateway is the authentication enforcement point required by the lab.

**Lab limitations:** There are no roles/permissions (so any authenticated user can reach event CRUD and seat lock/confirm/release routes), refresh tokens, rate limiting, or per-service token verification. Seat operations are intended for booking-service use, but the gateway currently only requires any valid token; there is no internal service credential or role check. Browser tokens are in `localStorage`, which is convenient for a demo but more exposed to an XSS issue than secure HTTP-only cookies. Kubernetes Secret values are base64 encoded, not a full external secret-management solution. Do not reuse these settings for production.

## 9. Configuration and secrets

Services read settings from environment variables so the same image can run under Compose and Kubernetes.

### Local `.env`

[init-dev-env.ps1](./scripts/init-dev-env.ps1) generates random values for:

- `DATABASE_PASSWORD`
- `JWT_SECRET_BASE64`
- `RABBITMQ_USERNAME`
- `RABBITMQ_PASSWORD`

It refuses to overwrite an existing `.env`. The file is local and git-ignored; do not commit it, paste it into a public chat, or use its credentials for a real deployment. `JWT_SECRET_BASE64` is decoded into a signing key by user service and gateway. The database and RabbitMQ passwords are ordinary credentials, not JWT keys.

### Kubernetes configuration

- [configmap.yaml](./k8s/configmap.yaml) contains non-secret database URLs, usernames, broker host/port, and service URLs.
- [deploy.sh](./deploy.sh) creates/updates the `ticketapp-secrets` Kubernetes Secret from `.env`.
- `k8s/apps.yaml` injects ConfigMap and Secret values into application Deployments.
- `k8s/data.yaml` injects the database and RabbitMQ credentials into their StatefulSets.

Kubernetes DNS examples:

```text
jdbc:postgresql://user-db:5432/users_db
http://event-service:8082
mongodb://mongodb:27017/notifications_db
rabbitmq:5672
```

## 10. Build and test

### Prerequisites

- JDK 17
- Maven 3.9+ (or a compatible Maven installation)
- Docker Desktop with Docker Compose
- Node.js 20+ for running the frontend outside Docker
- Minikube and Bash (Git Bash or WSL) for Kubernetes deployment
- `kubectl` for the resilience script; use a version compatible with the Minikube cluster
- `cloudflared` only if making the local frontend temporarily reachable from a phone

### Maven

From the repository root:

```powershell
mvn -DforkCount=0 package
```

`package` compiles the modules, runs tests, and packages JARs. `-DforkCount=0` runs tests in the Maven process; this has been used successfully for the auth-flow tests in this environment. A Mockito dynamic-agent warning may appear, but the tests passed.

To run only the user-service auth tests and the modules needed by it:

```powershell
mvn -pl user-service -am -DforkCount=0 test
```

There are focused auth integration tests using H2. A full live-stack integration check is provided separately by `scripts/e2e.ps1`.

### Frontend development

```powershell
Set-Location frontend
npm ci
npm run dev
```

Vite prints its local address (usually `http://localhost:5173`). Keep the backend/gateway available at `http://localhost:8080`; Vite proxies `/api` to it. For a production-asset build:

```powershell
npm run build
```

## 11. Run with Docker Compose

From the repository root in PowerShell:

```powershell
.\scripts\init-dev-env.ps1
docker compose --env-file .env up --build -d
docker compose ps
```

Open the frontend at `http://localhost:3000`. The gateway is at `http://localhost:8080`. Compose service names such as `user-db`, `booking-service`, and `rabbitmq` resolve through Compose's private network. `depends_on` health conditions help order startup; they do not replace application-level retry/resilience.

Useful Compose commands:

```powershell
docker compose ps
docker compose logs -f api-gateway booking-service event-service notification-service
docker compose logs -f notification-service
docker compose exec rabbitmq rabbitmqctl list_queues name messages_ready
docker compose down
```

`docker compose down` stops and removes containers/networks but keeps named volumes. `docker compose down -v` also deletes database/broker data; use it only if you intentionally want a clean reset.

Run the end-to-end flow:

```powershell
.\scripts\e2e.ps1
```

The script generates a unique test email, registers and logs in, fetches the first event/show/available seat, books it, and waits up to 30 seconds for the MongoDB notification.

To test a stopped notification consumer under **Docker Compose**:

```powershell
.\scripts\e2e.ps1 -StopNotificationDuringBooking
```

That option uses `docker compose stop/exec/start`, so it is Compose-specific; do not use that flag against the Minikube deployment.

If you reused older Phase 1 database volumes, they retain the credentials from when those volumes were first initialized. Changing `.env` does not change an existing PostgreSQL user's password. Preserve the data and rotate credentials intentionally, or remove old volumes only when you are certain the data can be discarded.

## 12. Deploy to Minikube

### Start and deploy

Minikube uses Docker Desktop as its driver in this setup. A 6 GiB / 4 CPU / 20 GiB disk allocation gives the five JVM services and databases room to start.

Create `.env` once if it does not already exist:

```powershell
.\scripts\init-dev-env.ps1
```

Start Minikube manually (or let `deploy.sh` start it if it is stopped):

```powershell
$mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
& $mk start --driver=docker --memory=6144 --cpus=4 --disk-size=20g --preload=false
```

From Git Bash or WSL, at the repository root:

```bash
bash ./deploy.sh
```

The script:

1. Checks Docker, Minikube, and `kubectl`; reads `.env` without printing its values.
2. Starts Minikube if it is not already running and selects the Minikube context.
3. Applies the `ticketapp` namespace and ConfigMap and creates/updates the Kubernetes Secret.
4. Loads the Postgres, MongoDB, and RabbitMQ base images into Minikube before applying their StatefulSets.
5. Applies database/broker StatefulSets and waits for their rollouts.
6. Builds five Java images and the frontend image with Docker Desktop.
7. Loads those images into Minikube's containerd image store using `minikube image load`.
8. Applies application Deployments/Services and waits for their rollouts.
9. Prints the frontend and gateway NodePort addresses.

**Why `minikube image load`:** This cluster uses containerd. Building an image in Docker Desktop does not automatically place it in the Minikube node's image store. The script explicitly loads each image so Kubernetes can use `imagePullPolicy: IfNotPresent` without trying to pull these local `:local` tags from a registry.

### Check cluster health

Use Minikube's bundled kubectl client to avoid version skew with a separately installed `kubectl`:

```powershell
$mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
& $mk status
& $mk kubectl -- get pods -n ticketapp
& $mk kubectl -- get deployments,services,pvc -n ticketapp
```

Expected workload names include `user-service`, `event-service`, `booking-service`, `notification-service`, `api-gateway`, `frontend`, three Postgres pods, `mongodb-0`, and `rabbitmq-0`. Wait for every pod's `READY` column to show `1/1`.

The frontend and gateway NodePorts in [apps.yaml](./k8s/apps.yaml) are:

| Service | NodePort | Typical purpose |
|---|---:|---|
| `frontend` | 30000 | Browser UI |
| `api-gateway` | 30080 | Direct API testing and resilience script |

On some Windows Docker-driver setups, the Minikube node IP/NodePort is not directly reachable from the host. A `kubectl port-forward` is a reliable local alternative.

### How the Kubernetes objects fit together

- **Namespace `ticketapp`:** Keeps the lab's objects grouped.
- **ConfigMap:** Non-secret URLs/hostnames and usernames.
- **Secret:** Database password, RabbitMQ credentials, JWT signing key.
- **Deployment:** Stateless app replicas. Each currently has one replica.
- **Service:** Stable DNS name and port in front of selected pods.
- **NodePort:** Exposes the frontend and gateway to the Minikube host.
- **StatefulSet:** Stable identity and storage for PostgreSQL, MongoDB, and RabbitMQ.
- **PVC / `volumeClaimTemplates`:** Persistent storage requests for databases and broker data.
- **Startup probe:** Gives slow-starting JVM/database containers time to initialize before liveness checks begin.
- **Readiness probe:** Keeps a not-yet-ready pod out of Service traffic.
- **Liveness probe:** Restarts a container that is alive as a process but no longer healthy.
- **Resource requests/limits:** Reserve and cap CPU/memory in a small local cluster. Java images also set `-Xmx256m` and a 128 MiB metaspace cap.

The five JVM application Deployments allow approximately five minutes for startup (`periodSeconds: 10`, `failureThreshold: 30`). First startup can be slow on a busy laptop; inspect logs/events before restarting pods.

## 13. Use the frontend from a phone

The backend stays on Minikube running on the laptop. The phone accesses only the frontend through a temporary Cloudflare Quick Tunnel. The frontend's Nginx proxy forwards `/api` requests from inside the cluster to the gateway; no database or individual backend service is exposed by the tunnel.

1. In **Terminal 1**, forward the frontend Service to the laptop:

   ```powershell
   $mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
   & $mk kubectl -- port-forward -n ticketapp svc/frontend 18081:80
   ```

   Keep this terminal running. On the laptop, the UI should now be available at `http://127.0.0.1:18081`.

2. In **Terminal 2**, start a Quick Tunnel:

   ```powershell
   & 'C:\Program Files (x86)\cloudflared\cloudflared.exe' tunnel --url 'http://127.0.0.1:18081' --no-autoupdate
   ```

   If `cloudflared` is on `PATH`, this shorter form also works:

   ```powershell
   cloudflared tunnel --url 'http://127.0.0.1:18081' --no-autoupdate
   ```

3. Open the generated `https://<random-name>.trycloudflare.com` URL on the phone. The URL changes when a new Quick Tunnel is created.
4. Keep Minikube, both terminals, the laptop, and its internet connection running while the phone uses the app.
5. Press `Ctrl+C` in the Cloudflare terminal and port-forward terminal to stop sharing.

Quick Tunnels are temporary and have no production uptime guarantee. Anyone with the URL can reach the public frontend and create an account. The application routes remain protected by the gateway JWT except registration/login. Do not use real credentials or sensitive data in a public demo.

## 14. Demonstration runbooks

### Normal booking demonstration

1. Start the frontend (Compose at `http://localhost:3000`, or Minikube using the port-forward/phone URL above).
2. Start a log viewer in another PowerShell window:

   ```powershell
   $mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
   & $mk kubectl -- logs -f deployment/notification-service -n ticketapp
   ```

3. Register a demo user or log in.
4. Select an event, then a show, then an available seat.
5. Press **Book**.
6. Show the confirmation and the **My bookings** / **Notifications** panels.
7. Point to the notification-service terminal. It logs `Fake email sent for booking ...` after consuming the RabbitMQ event.

The notification is asynchronous. If it is not visible immediately, use the UI's **Refresh bookings & notifications** action or allow the consumer a moment to process the message.

### Run the end-to-end test against Minikube

In one PowerShell window, forward the gateway:

```powershell
$mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
& $mk kubectl -- port-forward -n ticketapp svc/api-gateway 18080:8080
```

In another PowerShell window, from the repository root:

```powershell
.\scripts\e2e.ps1 -BaseUrl 'http://127.0.0.1:18080'
```

Do not pass `-StopNotificationDuringBooking` here; that special mode controls Docker Compose rather than Kubernetes.

### Resilience demonstration

The script [resilience-demo.ps1](./scripts/resilience-demo.ps1) registers a fresh account, selects three available seats, scales `event-service` to zero, checks that login/bookings/notifications still answer, makes three booking attempts that should remain pending, then restores the event service and confirms a booking.

Forward the gateway in one terminal:

```powershell
$mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
& $mk kubectl -- port-forward -n ticketapp svc/api-gateway 18080:8080
```

Then in a PowerShell terminal at the repository root:

```powershell
kubectl config use-context minikube
.\scripts\resilience-demo.ps1 -GatewayUrl 'http://127.0.0.1:18080'
```

The script calls the standalone `kubectl` command for scale/wait operations, so make sure `kubectl` is installed, is on `PATH`, and is compatible with the cluster. If it is not, update it or use the manual commands below. The script has a `finally` block to restore event service if an error occurs after scale-down.

Manual outage demonstration:

```powershell
$mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
& $mk kubectl -- scale deployment/event-service --replicas=0 -n ticketapp
& $mk kubectl -- get pods -n ticketapp
# While it is down, test login and existing bookings/notifications.
# A booking that needs a seat check should return PENDING_SEAT_CHECK.
& $mk kubectl -- scale deployment/event-service --replicas=1 -n ticketapp
& $mk kubectl -- rollout status deployment/event-service -n ticketapp --timeout=360s
```

Expected resilience behavior:

- Login still works because it is handled by user service.
- Existing booking/notification reads still work because they use booking and notification services.
- Event browsing depends on event service and is unavailable while event service is down.
- Booking creation responds through the fallback with `PENDING_SEAT_CHECK`; it is not falsely marked confirmed.
- After event service is healthy again, a new booking can be confirmed.

### Demonstrate a durable queued notification in Minikube

This is the Kubernetes equivalent of the Compose-only `-StopNotificationDuringBooking` scenario:

1. Start the notification-service log viewer shown above.
2. Scale the consumer down:

   ```powershell
   $mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
   & $mk kubectl -- scale deployment/notification-service --replicas=0 -n ticketapp
   ```

3. Make a confirmed booking through the frontend. The notification will not yet be written to MongoDB.
4. Inspect the ready queue count:

   ```powershell
   & $mk kubectl -- exec -n ticketapp rabbitmq-0 -- rabbitmqctl list_queues name messages_ready
   ```

5. Restart the consumer:

   ```powershell
   & $mk kubectl -- scale deployment/notification-service --replicas=1 -n ticketapp
   & $mk kubectl -- rollout status deployment/notification-service -n ticketapp --timeout=360s
   ```

6. Watch the log viewer and refresh the frontend notifications. The consumer should process the queued event.

Do not leave the consumer scaled to zero after the demonstration.

## 15. Logs, health, and troubleshooting

### Kubernetes commands

```powershell
$mk = 'C:\Program Files\Kubernetes\Minikube\minikube.exe'
& $mk kubectl -- get pods -n ticketapp
& $mk kubectl -- get services,pvc -n ticketapp
& $mk kubectl -- describe pod <pod-name> -n ticketapp
& $mk kubectl -- logs deployment/api-gateway -n ticketapp --tail=100
& $mk kubectl -- logs deployment/booking-service -n ticketapp --tail=100
& $mk kubectl -- logs deployment/event-service -n ticketapp --tail=100
& $mk kubectl -- logs deployment/notification-service -n ticketapp --tail=100
& $mk kubectl -- logs -f deployment/notification-service -n ticketapp
```

The same applications expose Actuator health endpoints internally, for example `/actuator/health/liveness` and `/actuator/health/readiness`. Kubernetes probes call these directly on each application pod; the gateway JWT filter is not involved in pod-to-pod probes.

### Common problems

| Symptom | Likely cause and response |
|---|---|
| `init-dev-env.ps1` says `.env already exists` | It intentionally refuses to overwrite credentials. Reuse the current file; do not delete it unless you understand existing volume credentials. |
| Spring service is `0/1` for a while after deployment | JVM startup can take several minutes on a resource-limited Windows/Docker host. Check `kubectl logs` and pod events. The startup probe allows up to five minutes before restart. |
| `ImagePullBackOff` for a `:local` app image | Ensure the Docker build completed and `deploy.sh` ran `minikube image load` for that image. Host Docker images are not automatically in Minikube's containerd store. |
| Gateway returns `401 Unauthorized` | Register/login first, send `Authorization: Bearer <accessToken>`, and check whether the one-hour token expired. `/auth/register` and `/auth/login` are the public application routes. |
| Booking is `PENDING_SEAT_CHECK` | Event service was unavailable, timed out, or reported seats unavailable. Check event-service health and seat status. Pending records are not automatically retried by a background worker. |
| Booking is confirmed but notification is not visible yet | Notification is asynchronous. Check RabbitMQ queue count and notification-service logs; refresh after the consumer processes it. |
| Minikube NodePort is not reachable on Windows | Use `kubectl port-forward` for the frontend or gateway, then use the local forwarded port. |
| `kubectl` prints version-skew warnings | Use `minikube kubectl -- ...` for direct commands or install a standalone kubectl version compatible with the cluster. The deployment script uses Minikube's bundled client. |
| PostgreSQL reports password authentication failure after changing `.env` | Existing named volumes keep the database password from their original initialization. Rotate credentials deliberately or use fresh volumes only if data loss is acceptable. |
| RabbitMQ reports a connection failure during first startup | Broker startup may lag the Java services on a constrained host. Check `rabbitmq-0`, wait for its readiness probe, then inspect application logs. |
| Port already in use | Check common local ports: 3000, 8080-8084, 5433-5435, 5672, 15672, 27017, and the Minikube NodePorts 30000/30080. Stop the conflicting app or choose another local port-forward port. |

## 16. Design trade-offs and known limitations

These are useful to mention honestly in a project defense:

- **No transactional outbox:** Booking state and RabbitMQ publication are separate operations. If the booking database commits `CONFIRMED` and the broker is unavailable before the event is published, the database update and notification event are not atomic. A production system would use an outbox and a publisher/relay.
- **Publisher confirms are not an outbox:** Correlated publisher confirms and returns are enabled in booking service configuration, but the publisher does not wait for or handle a confirm/return callback before the booking response completes.
- **Pending bookings are not reconciled:** The fallback leaves the booking in `PENDING_SEAT_CHECK`. There is no background job that retries or expires that booking after event service recovers.
- **Seat lock is a lab workflow:** Locks expire in ten minutes, but there is no scheduled cleanup job; expired locks are treated as available when queried/locked. A production design would define a reservation lifecycle and cleanup/reconciliation policy.
- **No payment service or pricing:** A successful seat confirmation is the end of this demo's booking flow. No payment authorization, refund, ticket QR code, or real email is implemented.
- **No authorization roles:** Gateway validates identity, not roles. Authenticated users can call the event CRUD routes through the gateway.
- **Gateway is the trust boundary:** Internal services trust `X-User-Id`; do not expose their ClusterIP services directly or accept that header from an untrusted network.
- **JWT key sharing:** User service and gateway share an HMAC signing secret. This is simple for a lab; asymmetric signing or a dedicated identity provider can reduce shared-secret exposure.
- **LocalStorage token:** Convenient for the React demo, but not the strongest browser token-storage option for a production application.
- **Kubernetes secrets:** The manifests reference a Kubernetes Secret, but a basic cluster Secret is not a replacement for a cloud secret manager and encryption-at-rest policy.
- **Single replicas:** App Deployments and the local database/broker StatefulSets use one replica. This demonstrates deployment and recovery, not high availability.
- **Temporary phone URL:** Cloudflare Quick Tunnel is public and temporary, and depends on the laptop, Minikube, port-forward, network, and tunnel process staying alive.
- **No full response DTO layer everywhere:** Some event endpoints serialize JPA entities directly. A larger public API should use explicit response DTOs and API versioning.

## 17. Project-defense questions and answers

**Why split this into microservices instead of one Spring application?**  
The lab demonstrates independently deployable services, separate data ownership, service-to-service communication, failure isolation, and Kubernetes deployment. Each service can be built, deployed, and scaled independently.

**Why does each service own a database?**  
It prevents other services from coupling to private tables. Booking asks event service for seat state through its API; it does not query the event database. This allows each service to evolve its schema independently.

**Why use PostgreSQL for three services and MongoDB for notifications?**  
Users, events/seats, and bookings have relational constraints and transactional updates. Notification records are event-shaped documents and do not need joins to booking tables.

**Why use both synchronous HTTP and asynchronous RabbitMQ?**  
The booking service needs an immediate seat-lock/confirmation result before it can truthfully respond `CONFIRMED`, so it calls event service synchronously. Notification delivery can happen after the booking response, so RabbitMQ decouples it.

**What exactly is the circuit breaker protecting?**  
It protects the booking-to-event seat-lock workflow from waiting indefinitely or repeatedly calling a failing event service. The time limiter provides a two-second bound; the circuit breaker opens after the configured failure threshold and invokes the fallback.

**What does `PENDING_SEAT_CHECK` mean?**  
The booking record was created, but the app could not confirm seat availability. It is not a confirmed ticket and does not produce a `BookingConfirmed` event.

**How is a request authenticated?**  
User service issues an HMAC-signed JWT after login. Gateway verifies the signature and expiry, extracts the user ID from the subject, overwrites `X-User-Id`, and routes the request.

**Why no Eureka?**  
Docker Compose and Kubernetes already provide service-name DNS. In Kubernetes, `event-service` resolves to the event Service, so a separate registry would duplicate platform discovery.

**How does notification durability work?**  
The exchange and queue are durable, the publisher sends persistent messages, RabbitMQ uses a PVC in Kubernetes, and the listener acknowledges after handling. If the consumer is temporarily down, RabbitMQ holds messages for later delivery.

**What is the difference between a Deployment and a StatefulSet here?**  
Deployments run replaceable stateless app replicas. StatefulSets give databases and RabbitMQ stable identities and persistent volume claims.

**What do readiness, liveness, and startup probes do?**  
Startup gives a slow process time to initialize; readiness controls whether a pod receives Service traffic; liveness restarts a process that has become unhealthy.

**How do you prove the notification event happened?**  
Watch `notification-service` logs for `Fake email sent for booking ...`, inspect the user's notifications in the UI/API, or inspect the RabbitMQ ready queue while the consumer is stopped.

**Is this production-ready?**  
No. It is a working teaching/demo system. It intentionally omits an outbox, payment, real email, role-based authorization, automated pending-booking reconciliation, production secret management, multiple replicas, and comprehensive load/security testing.

## 18. How to recreate the project from an empty repository

This is the implementation order and the reason each step comes before the next:

1. **Create the parent Maven project and module directories.** Add Java 17, Spring Boot, and Spring Cloud version management. This gives every service a consistent build baseline.
2. **Create one Spring Boot entry point per backend module.** Keep package roots under `com.ticketapp.<service>` so component scanning stays local to the service.
3. **Implement persistence boundaries and migrations.** Add each service's entities, repositories, PostgreSQL/Mongo configuration, and Flyway SQL before writing workflows against the data.
4. **Build user registration and login.** Add validated request records, BCrypt, JWT creation, and auth integration tests.
5. **Add the API gateway.** Route requests by path, validate the JWT, and derive the trusted user ID header from the token.
6. **Build event/show/seat APIs.** Seed sample data and implement seat state/lock/confirm/release behavior. This establishes the API that booking service will call.
7. **Build booking orchestration.** Persist a pending record, call event service through OpenFeign, add Resilience4j fallback/timeout behavior, then publish only confirmed bookings.
8. **Add RabbitMQ and notification service.** Define the durable exchange/queue/binding, consume the event, persist Mongo notification, and expose a user-scoped read API.
9. **Create the React frontend.** Implement auth, event/show/seat browsing, booking, account history, and notification view. Route browser requests through `/api`.
10. **Add Docker Compose.** Start the separate databases, broker, services, and frontend on one private network with health checks and named volumes.
11. **Add multi-stage Dockerfiles.** Build JAR/static assets in build images, then copy only runtime artifacts into small Java/Nginx images.
12. **Add Kubernetes manifests.** Use Deployments for app containers, StatefulSets/PVCs for data systems, Services for DNS, ConfigMaps for non-secrets, Secrets for credentials, and probes/resources for operations.
13. **Automate deployment and verification.** The deploy script builds, loads images into Minikube, applies manifests, waits for rollout; E2E and resilience scripts provide repeatable demos.
14. **Test both the normal and failure paths.** Verify registration through notification, then make event service unavailable and show fallback behavior without claiming the booking was confirmed.

## 19. Glossary

| Term | Meaning in this project |
|---|---|
| API Gateway | The public backend entry point that routes requests and verifies JWTs |
| Bearer token | JWT sent in the HTTP `Authorization` header |
| Circuit breaker | Stops repeated calls to a failing downstream service and uses fallback behavior |
| ConfigMap | Kubernetes object for non-secret configuration |
| DTO / request record | Validated data shape accepted by an API, separate from persisted entities where implemented |
| Entity | JPA object mapped to a relational database table |
| Feign client | Declarative Java HTTP client used by booking service to call event service |
| Flyway | Versioned SQL migration tool run when a service starts |
| Headless Service | Kubernetes Service without a cluster IP, used to provide stable StatefulSet DNS |
| HMAC | Symmetric signing mechanism used for JWTs; issuer and verifier share a secret |
| NodePort | Kubernetes Service type that exposes a port on the Minikube node |
| Persistent message | RabbitMQ message marked to survive broker restart when stored in a durable queue |
| PVC | PersistentVolumeClaim; request for storage used by a StatefulSet |
| Readiness probe | Tells Kubernetes whether a pod should receive service traffic |
| StatefulSet | Kubernetes controller intended for workloads needing stable identity/storage |
| Time limiter | Resilience4j limit on how long the asynchronous seat-check operation may take |
| `X-User-Id` | Internal identity header set by the gateway from the verified JWT subject |
