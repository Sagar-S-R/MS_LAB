# Graph Report - Project-2  (2026-11-25)

## Corpus Check
- Corpus is ~10,381 words - fits in a single context window. You may not need a graph.

## Summary
- 940 nodes · 1561 edges · 70 communities (54 shown, 16 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 47 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Community 0
- Community 1
- Community 2
- Community 3
- Community 4
- Community 5
- Community 6
- Community 7
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 13
- Community 14
- Community 15
- Community 16
- Community 17
- Community 18
- Community 19
- Community 20
- Community 21
- Community 22
- Community 23
- Community 24
- Community 25
- Community 26
- Community 27
- Community 28
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33
- Community 34
- Community 35
- Community 36
- Community 37
- Community 38
- Community 39
- Community 40
- Community 41
- Community 42
- Community 43
- Community 44
- Community 45
- Community 46
- Community 47
- Community 48
- Community 49
- Community 50
- Community 51
- Community 52
- Community 53
- Community 54
- Community 55
- Community 56
- Community 57
- Community 58
- Community 59
- Community 60
- Community 62
- Community 63
- Community 64
- Community 65
- Community 66
- Community 67

## God Nodes (most connected - your core abstractions)
1. `EventService` - 23 edges
2. `ShowSeat` - 22 edges
3. `Booking` - 20 edges
4. `Event` - 20 edges
5. `EventShow` - 17 edges
6. `compilerOptions` - 17 edges
7. `compilerOptions` - 15 edges
8. `selector` - 14 edges
9. `NotificationRecord` - 14 edges
10. `UserAccount` - 13 edges

## Surprising Connections (you probably didn't know these)
- `BookingController` --references--> `BookingService`  [EXTRACTED]
  booking-service/src/main/java/com/ticketapp/bookingservice/booking/BookingController.java → booking-service/src/main/java/com/ticketapp/bookingservice/booking/BookingService.java
- `BookingService` --references--> `BookingEventPublisher`  [EXTRACTED]
  booking-service/src/main/java/com/ticketapp/bookingservice/booking/BookingService.java → booking-service/src/main/java/com/ticketapp/bookingservice/messaging/BookingEventPublisher.java
- `EventService` --references--> `EventRepository`  [EXTRACTED]
  event-service/src/main/java/com/ticketapp/eventservice/api/EventService.java → event-service/src/main/java/com/ticketapp/eventservice/event/EventRepository.java
- `EventService` --references--> `ShowSeatRepository`  [EXTRACTED]
  event-service/src/main/java/com/ticketapp/eventservice/api/EventService.java → event-service/src/main/java/com/ticketapp/eventservice/seat/ShowSeatRepository.java
- `EventService` --references--> `EventShowRepository`  [EXTRACTED]
  event-service/src/main/java/com/ticketapp/eventservice/api/EventService.java → event-service/src/main/java/com/ticketapp/eventservice/show/EventShowRepository.java

## Import Cycles
- None detected.

## Communities (70 total, 16 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.00
Nodes (36): dependencies, react@^18.3.1, react-dom@^18.3.1, devDependencies, @types/node@^22.10.2, @types/react@^18.3.12, @types/react-dom@^18.3.1, typescript@^5.7.2 (+28 more)

### Community 1 - "Community 1"
Cohesion: 0.00
Nodes (13): Booking, BookingRepository, BookingRequest, BookingService, BookingStatus, CONFIRMED, PENDING_SEAT_CHECK, SeatLockService (+5 more)

### Community 2 - "Community 2"
Cohesion: 0.00
Nodes (42): instances, password, url, username, health, web, cancel-running-future, failure-rate-threshold (+34 more)

### Community 3 - "Community 3"
Cohesion: 0.00
Nodes (4): BookingEventPublisher, BookingConfirmedListener, NotificationRecord, NotificationRepository

### Community 4 - "Community 4"
Cohesion: 0.00
Nodes (7): AuthResponse, AuthService, JwtService, LoginRequest, RegisterRequest, UserAccount, UserRepository

### Community 5 - "Community 5"
Cohesion: 0.00
Nodes (30): app, jwt, password, url, username, health, web, include (+22 more)

### Community 6 - "Community 6"
Cohesion: 0.00
Nodes (27): Service user-db, Service booking-db, StatefulSet booking-db, Service mongodb, Service rabbitmq, StatefulSet rabbitmq, name, namespace (+19 more)

### Community 7 - "Community 7"
Cohesion: 0.00
Nodes (5): EventController, EventRequest, EventService, SeatController, Event

### Community 8 - "Community 8"
Cohesion: 0.00
Nodes (3): BookingMessagingConfig, NotificationMessagingConfig, SecurityConfig

### Community 9 - "Community 9"
Cohesion: 0.00
Nodes (24): mongodb, health, web, include, probes, simple, management, endpoint (+16 more)

### Community 11 - "Community 11"
Cohesion: 0.00
Nodes (3): BookingController, NotificationController, AuthController

### Community 13 - "Community 13"
Cohesion: 0.00
Nodes (22): password, url, username, health, web, include, enabled, probes (+14 more)

### Community 14 - "Community 14"
Cohesion: 0.00
Nodes (21): app, jwt, gateway, health, web, include, routes, probes (+13 more)

### Community 15 - "Community 15"
Cohesion: 0.00
Nodes (4): ApiExceptionHandler, ApiExceptionHandler, ApiExceptionHandler, ApiExceptionHandler

### Community 17 - "Community 17"
Cohesion: 0.00
Nodes (19): healthcheck, healthcheck, interval, retries, test, timeout, healthcheck, image (+11 more)

### Community 18 - "Community 18"
Cohesion: 0.00
Nodes (18): compilerOptions, allowImportingTsExtensions, jsx, lib, module, moduleDetection, moduleResolution, noEmit (+10 more)

### Community 19 - "Community 19"
Cohesion: 0.00
Nodes (5): ApiGatewayApplication, BookingServiceApplication, EventServiceApplication, NotificationServiceApplication, UserServiceApplication

### Community 20 - "Community 20"
Cohesion: 0.00
Nodes (18): environment, environment, BOOKING_SERVICE_URL, DATABASE_PASSWORD, DATABASE_URL, DATABASE_USERNAME, EVENT_SERVICE_URL, JWT_SECRET_BASE64 (+10 more)

### Community 21 - "Community 21"
Cohesion: 0.00
Nodes (17): apiVersion, data, BOOKING_DATABASE_URL, BOOKING_SERVICE_URL, DATABASE_USERNAME, EVENT_DATABASE_URL, EVENT_SERVICE_URL, MONGODB_URI (+9 more)

### Community 22 - "Community 22"
Cohesion: 0.00
Nodes (7): EventRepository, SeatStatus, AVAILABLE, BOOKED, LOCKED, ShowSeatRepository, EventShowRepository

### Community 23 - "Community 23"
Cohesion: 0.00
Nodes (17): depends_on, condition, condition, depends_on, booking-db, booking-service, event-service, mongodb (+9 more)

### Community 24 - "Community 24"
Cohesion: 0.00
Nodes (16): compilerOptions, allowImportingTsExtensions, lib, module, moduleDetection, moduleResolution, noEmit, noUnusedLocals (+8 more)

### Community 26 - "Community 26"
Cohesion: 0.00
Nodes (3): ShowRequests, ShowRequest, EventShow

### Community 27 - "Community 27"
Cohesion: 0.00
Nodes (5): SeatRequests, ConfirmRequest, LockRequest, LockResponse, SeatResponse

### Community 29 - "Community 29"
Cohesion: 0.00
Nodes (14): StatefulSet user-db, replicas, serviceName, template, volumeClaimTemplates, spec, spec, spec (+6 more)

### Community 30 - "Community 30"
Cohesion: 0.00
Nodes (14): app, name, port, targetPort, app, matchLabels, spec, spec (+6 more)

### Community 31 - "Community 31"
Cohesion: 0.00
Nodes (13): user-db, services, user-db, user-service, condition, image, ports, restart (+5 more)

### Community 32 - "Community 32"
Cohesion: 0.00
Nodes (13): spec, apiVersion, kind, metadata, spec, spec, Deployment frontend, app (+5 more)

### Community 33 - "Community 33"
Cohesion: 0.00
Nodes (12): app, name, nodePort, port, targetPort, app, matchLabels, spec (+4 more)

### Community 34 - "Community 34"
Cohesion: 0.00
Nodes (11): healthcheck, image, ports, restart, expose, healthcheck, image, restart (+3 more)

### Community 35 - "Community 35"
Cohesion: 0.00
Nodes (11): environment, image, ports, restart, volumes, POSTGRES_DB, POSTGRES_PASSWORD, POSTGRES_USER (+3 more)

### Community 36 - "Community 36"
Cohesion: 0.00
Nodes (11): metadata, apiVersion, kind, metadata, Service frontend, Deployment notification-service, name, namespace (+3 more)

### Community 37 - "Community 37"
Cohesion: 0.00
Nodes (10): env, image, imagePullPolicy, livenessProbe, name, ports, readinessProbe, resources (+2 more)

### Community 38 - "Community 38"
Cohesion: 0.00
Nodes (10): env, image, livenessProbe, name, ports, readinessProbe, resources, startupProbe (+2 more)

### Community 39 - "Community 39"
Cohesion: 0.00
Nodes (9): RABBITMQ_DEFAULT_PASS, RABBITMQ_DEFAULT_USER, environment, healthcheck, image, ports, restart, volumes (+1 more)

### Community 40 - "Community 40"
Cohesion: 0.00
Nodes (8): build, build, context, dockerfile, build, build, build, build

### Community 41 - "Community 41"
Cohesion: 0.00
Nodes (8): condition, api-gateway, depends_on, healthcheck, image, ports, restart, frontend

### Community 42 - "Community 42"
Cohesion: 0.00
Nodes (8): event-db, condition, depends_on, expose, healthcheck, image, restart, event-service

### Community 43 - "Community 43"
Cohesion: 0.00
Nodes (7): apiVersion, kind, Deployment event-service, Service api-gateway, apiVersion, kind, metadata

### Community 44 - "Community 44"
Cohesion: 0.00
Nodes (6): volumes, booking-db-data, event-db-data, mongodb-data, rabbitmq-data, user-db-data

### Community 45 - "Community 45"
Cohesion: 0.00
Nodes (5): image, ports, restart, volumes, event-db

### Community 46 - "Community 46"
Cohesion: 0.00
Nodes (5): apiVersion, kind, metadata, spec, Deployment api-gateway

### Community 47 - "Community 47"
Cohesion: 0.00
Nodes (5): apiVersion, kind, metadata, spec, Deployment booking-service

### Community 48 - "Community 48"
Cohesion: 0.00
Nodes (5): apiVersion, kind, metadata, spec, Deployment user-service

### Community 49 - "Community 49"
Cohesion: 0.00
Nodes (5): Service user-service, apiVersion, kind, metadata, spec

### Community 50 - "Community 50"
Cohesion: 0.00
Nodes (5): Service event-service, apiVersion, kind, metadata, spec

### Community 51 - "Community 51"
Cohesion: 0.00
Nodes (5): Service booking-service, apiVersion, kind, metadata, spec

### Community 52 - "Community 52"
Cohesion: 0.00
Nodes (5): Service notification-service, apiVersion, kind, metadata, spec

### Community 53 - "Community 53"
Cohesion: 0.00
Nodes (4): apiVersion, kind, metadata, name

### Community 55 - "Community 55"
Cohesion: 0.00
Nodes (4): Service event-db, apiVersion, kind, metadata

### Community 56 - "Community 56"
Cohesion: 0.00
Nodes (4): StatefulSet event-db, apiVersion, kind, metadata

### Community 57 - "Community 57"
Cohesion: 0.00
Nodes (4): StatefulSet mongodb, apiVersion, kind, metadata

### Community 58 - "Community 58"
Cohesion: 0.00
Nodes (4): requests, accessModes, resources, spec

### Community 60 - "Community 60"
Cohesion: 0.00
Nodes (3): app, labels, metadata

## Knowledge Gaps
- **11 isolated node(s):** `com.ticketapp:api-gateway`, `com.ticketapp:booking-service`, `CONFIRMED`, `PENDING_SEAT_CHECK`, `com.ticketapp:event-service` (+6 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 358 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **16 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.