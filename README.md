# TicketApp

BookMyShow-lite microservices lab: Java 17, Spring Boot 3, PostgreSQL, MongoDB, RabbitMQ, React/Vite, Docker Compose, and Minikube.

For the full architecture, service-by-service walkthrough, commands, demo runbooks, and project-defense Q&A, see [PROJECT_GUIDE.md](./PROJECT_GUIDE.md).

## Architecture

```mermaid
flowchart LR
  Browser --> UI[React frontend]
  UI -->|/api proxy| GW[API gateway]
  GW -->|JWT checked; X-User-Id| User[user-service]
  GW --> Event[event-service]
  GW --> Booking[booking-service]
  GW --> Notify[notification-service]
  User --> UserDB[(users Postgres)]
  Event --> EventDB[(events Postgres)]
  Booking --> BookingDB[(bookings Postgres)]
  Booking -->|OpenFeign seat lock/confirm| Event
  Booking -->|BookingConfirmed| MQ[(durable RabbitMQ queue)]
  MQ --> Notify
  Notify --> Mongo[(notifications MongoDB)]
```

Services use Kubernetes DNS in the cluster; Eureka is not used. Only the gateway validates JWTs for application routes. It removes any client-supplied `X-User-Id` and forwards the authenticated token subject to downstream services.

## Rubric mapping

| Rubric | Implementation |
|---|---|
| Minikube deployment | `k8s/` manifests, NodePorts, persistent volumes, and `deploy.sh` |
| Service-owned databases | Separate user, event, and booking Postgres instances; notification MongoDB |
| Cross-service communication | Booking calls event synchronously; confirmed bookings publish to RabbitMQ |
| Resilience | Booking circuit breaker and timeout return `PENDING_SEAT_CHECK` if event-service is unavailable |
| Gateway security | JWT verification on every application route except `/auth/**` |

## Run with Docker Compose

Prerequisites: Docker Desktop with the Compose plugin, Java 17, Maven, and Node.js 20+ (Node.js is only needed for frontend development).

From the repository root in PowerShell:

```powershell
.\scripts\init-dev-env.ps1
docker compose --env-file .env up --build -d
docker compose ps
```

Open the frontend at [http://localhost:3000](http://localhost:3000). It proxies `/api` requests through the gateway at port 8080. RabbitMQ management UI is [http://localhost:15672](http://localhost:15672); credentials are in `.env`.

The initializer generates random local database, broker, and JWT credentials. `.env` is git-ignored; keep it private and use managed secrets outside a local lab.

If you already initialized the Phase 1 Postgres volumes, those databases still use the original `ticketapp_dev` password. To keep their data, set `DATABASE_PASSWORD=ticketapp_dev` in `.env` before starting the services, or rotate the password in each existing database to the new value. The generated password is used automatically for fresh volumes.

If you started the Phase 1 RabbitMQ container before the app credentials were added, its existing data volume may still only have the default `guest` account. After `docker compose up`, create the configured account once (replace the values with your `.env` settings if changed):

```powershell
$rabbitPassword = (Get-Content .env | Where-Object { $_ -like 'RABBITMQ_PASSWORD=*' }).Split('=', 2)[1]
docker compose exec rabbitmq rabbitmqctl add_user ticketapp $rabbitPassword
docker compose exec rabbitmq rabbitmqctl set_permissions -p / ticketapp ".*" ".*" ".*"
```

Run the end-to-end flow (register → login → browse → book → notification):

```powershell
.\scripts\e2e.ps1
```

The script requires a reachable Compose stack and exits with an error if the booking or notification is missing.

To verify that confirmed events survive a stopped consumer and are processed after it returns:

```powershell
.\scripts\e2e.ps1 -StopNotificationDuringBooking
```

It stops only the Compose notification consumer, confirms that RabbitMQ has queued the event, restarts the consumer, and waits for the stored notification. A `finally` block attempts to restart the consumer if the check fails.

Quick gateway smoke test from PowerShell:

```powershell
$login = curl.exe -s -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" -d '{"email":"sagar@example.com","password":"correct-horse-17"}' | ConvertFrom-Json
$token = $login.accessToken
curl.exe -H "Authorization: Bearer $token" http://localhost:8080/events
curl.exe -H "Authorization: Bearer $token" http://localhost:8080/bookings/me
```

For a fresh database, register the account first with `POST /auth/register`.

To run the frontend in Vite during UI development, keep the backend stack running and use another terminal:

```powershell
Set-Location frontend
npm ci
npm run dev
```

Vite serves the UI at [http://localhost:5173](http://localhost:5173) and proxies API requests to port 8080.

## Run and demo on Minikube

Install Docker Desktop, Minikube, kubectl, and Bash (Git Bash or WSL on Windows). Start a single-node cluster with enough space for the five JVM services and databases:

```powershell
minikube start --driver=docker --memory=6144 --cpus=4 --disk-size=20g
.\scripts\init-dev-env.ps1
```

Run the initializer only once; it refuses to overwrite an existing `.env`. From Git Bash or WSL at the repository root:

```bash
bash ./deploy.sh
```

The script loads `.env`, creates the namespace, ConfigMap, and Kubernetes Secret; provisions Postgres, MongoDB, and RabbitMQ StatefulSets/PVCs; builds the application images with Docker and loads them into Minikube's containerd image store; then deploys and waits for each app's readiness.

Open the app at `http://$(minikube ip):30000`. The gateway NodePort is `http://$(minikube ip):30080`. Check deployment health:

```powershell
kubectl get pods,services,pvc -n ticketapp
kubectl get pods -n ticketapp -w
```

With the Docker driver on Windows, the Minikube node IP may not be reachable directly. In a separate terminal, use `minikube service frontend --url -n ticketapp` and `minikube service api-gateway --url -n ticketapp`; keep the proxy terminal open and use the printed gateway URL for scripts:

```powershell
.\scripts\resilience-demo.ps1 -GatewayUrl "http://127.0.0.1:<gateway-port>"
```

All service Deployments have Actuator liveness/readiness probes and bounded CPU/memory; Java containers use `-Xmx256m`. Databases and RabbitMQ each have a persistent volume claim.

## Resilience demonstration

With the Minikube stack deployed, run this from PowerShell:

```powershell
.\scripts\resilience-demo.ps1
```

It reads a seeded show and available seat, scales `event-service` to zero, logs in while it is down, checks bookings and notifications still answer, and submits a booking. Expected output includes:

```text
PASS: login, bookings, and notifications still answer while event-service is down.
PASS: three booking attempts used the timeout/circuit-breaker fallback.
PASS: event-service recovered; booking returned CONFIRMED.
```

The script restores `event-service` to one replica in a `finally` block. To inspect manually:

```powershell
kubectl scale deployment/event-service --replicas=0 -n ticketapp
kubectl get pods -n ticketapp
kubectl scale deployment/event-service --replicas=1 -n ticketapp
kubectl rollout status deployment/event-service -n ticketapp --timeout=180s
```

## Useful commands

```powershell
docker compose logs -f api-gateway booking-service event-service notification-service
docker compose exec rabbitmq rabbitmqctl list_queues name messages_ready
docker compose down
mvn -DskipTests clean test-compile
mvn -pl user-service -am -DforkCount=0 test
```

The auth integration tests use an in-memory H2 database and a randomly generated test signing key. Local database, broker, and JWT credentials are generated into `.env`; keep that file private.
