# LifeOS API Gateway

Reactive Spring Cloud Gateway that acts as the single entry point for the LifeOS microservices platform. Validates JWTs, injects `X-User-Id` headers, and routes traffic to auth, habit, and finance services.

## Run & Operate

- `cd artifacts/lifeos-api-gateway && mvn spring-boot:run` — run the gateway (port 8080 by default)
- `cd artifacts/lifeos-api-gateway && mvn test` — run tests
- `cd artifacts/lifeos-api-gateway && mvn package` — build a fat JAR

## Required Environment Variables

| Variable           | Description                              | Example                        |
|--------------------|------------------------------------------|--------------------------------|
| `JWT_SECRET`       | HMAC-SHA256 signing key (≥32 chars)      | `supersecret...`               |
| `AUTH_SERVICE_URL` | Base URL of the auth service             | `http://auth-service:8081`     |
| `HABIT_SERVICE_URL`| Base URL of the habit service            | `http://habit-service:8082`    |
| `FINANCE_SERVICE_URL`| Base URL of the finance service        | `http://finance-service:8083`  |
| `SERVER_PORT`      | Port to bind (default 8080)              | `8080`                         |

## Stack

- Java 17 (GraalVM 22.3), Maven
- Spring Boot 3.2.3
- Spring Cloud Gateway 2023.0.0 (reactive / Netty — NOT servlet/Tomcat)
- Spring Security (reactive: `SecurityWebFilterChain`)
- JJWT 0.12.3

## Architecture

### Routes

| Path                 | Upstream              | JWT Required |
|----------------------|-----------------------|--------------|
| `/auth/**`           | `AUTH_SERVICE_URL`    | No           |
| `/api/habits/**`     | `HABIT_SERVICE_URL`   | Yes          |
| `/api/transactions/**` | `FINANCE_SERVICE_URL` | Yes        |

### Filters (execution order)

1. **JwtAuthenticationFilter** (`HIGHEST_PRECEDENCE + 1`)  
   Validates Bearer JWT. On success, strips Authorization header and injects `X-User-Id`. On failure, short-circuits with `401`.
2. **RequestLoggingFilter** (`HIGHEST_PRECEDENCE + 2`)  
   Logs method, path, upstream route, status, and latency. Generates/propagates `X-Correlation-Id` via MDC.

### Downstream contract

- Downstream services receive `X-User-Id` (the JWT `sub` claim) and `X-Correlation-Id`.
- Downstream services **must never re-validate the JWT** — they should trust `X-User-Id` only.

### Error response shape

All gateway errors return:
```json
{ "error": "UNAUTHORIZED", "code": 401, "message": "..." }
```

## Where things live

- `artifacts/lifeos-api-gateway/` — Maven project root
- `src/main/java/com/lifeos/gateway/filter/JwtAuthenticationFilter.java` — JWT validation & header injection
- `src/main/java/com/lifeos/gateway/filter/RequestLoggingFilter.java` — request logging with correlation ID
- `src/main/java/com/lifeos/gateway/exception/GlobalExceptionHandler.java` — global error handler
- `src/main/java/com/lifeos/gateway/config/SecurityConfig.java` — reactive security config
- `src/main/resources/application.yml` — routes, timeouts, logging

## Architecture Decisions

- **Reactive security (`SecurityWebFilterChain`)** — Spring Cloud Gateway is Netty-based; servlet-stack security (`SecurityFilterChain`) is incompatible.
- **JWT validation in a GlobalFilter, not a Spring Security filter** — keeps auth logic co-located with gateway logic; security layer stays passive (all routes `permitAll`) and is used only for configuration hooks.
- **X-User-Id injection** — downstream services are fully decoupled from auth; they never see or parse a JWT.
- **MDC correlationId** — explicitly added to log messages (not only via MDC pattern) for reliability across Reactor thread-switching.

## User Preferences

_Populate as you build._

## Gotchas

- `JWT_SECRET` must be at least 32 characters for HMAC-SHA256.
- Do not add Tomcat or servlet-stack dependencies — they are incompatible with the reactive stack.
- Circular-breaker filter requires `spring-cloud-starter-circuitbreaker-reactor-resilience4j` if you want real fallback behavior (currently the fallback route returns 404 because there is no `/fallback` handler — add one if needed).
