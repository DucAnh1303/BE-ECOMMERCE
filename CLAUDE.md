# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository layout

Backend for ShopDA: five **independent** Spring Boot 3.5 / Java 21 Gradle projects. There is no root Gradle build, so you run every Gradle command from inside a service directory with that service's own `./gradlew`.

| Dir | App name | Port | Storage | Base package |
|---|---|---|---|---|
| `gateway` | GATEWAY-SERVICE | 8080 | — (WebFlux, Spring Cloud Gateway) | `be_service.gateway` |
| `be_service_auth` | AUTH-SERVICE | 8089 | PostgreSQL `auth_db` :5432 + Redis | `web.com.auth` |
| `be_service_product` | PRODUCT-SERVICE | 8088 | MySQL `product_db` :3306 + Redis + Kafka | `com.service.product` |
| `be_service_order` | ORDER-SERVICE | 8087 | MySQL `order_db` :3307 + Redis + Kafka | `com.service.order` |
| `be_service_notice` | NOTICE-SERVICE | 8086 | Redis + Kafka (no DB), STOMP WebSocket | `com.service.notice.notice` |

## Commands

```bash
# Infrastructure: Postgres, Redis, 2x MySQL, Kafka (KRaft), Kafka UI on :8090
docker compose -f docker/docker-compose.yml up -d

# Per service (cd into the service dir first)
./gradlew build                 # compile + test
./gradlew build -x test         # compile only
./gradlew bootRun               # run
./gradlew test --tests 'web.com.auth.AuthenticationTests'          # single test class
./gradlew test --tests 'web.com.auth.AuthenticationTests.someMethod' # single method

# Auth RSA keypair — generate once per machine before first auth run (both PEMs are gitignored)
be_service_auth/scripts/generate-rsa-keys.sh
```

There is no lint setup, and the tests are minimal (Spring context smoke tests only). Swagger UI is at `/swagger-ui` and the OpenAPI JSON at `/api-docs` on the auth, product and order services. Kafka is reached from the host at `localhost:9094`, and from inside containers at `kafka:9092`.

## Architecture

**Routing.** Eureka was removed; the commented-out Eureka config is leftover. Instead, `gateway/src/main/resources/application.yaml` defines static `simple` discovery instances, overridable with the `*_HOST`/`*_PORT` env vars. `StaticLoadBalancerConfig` maps these paths to `lb://<APP-NAME>`:
- `/api/v1/auth/**` and `/api/v1/user/**` → auth
- `/api/v1/product/**` → product
- `/api/v1/order/**` → order
- `/ws/notice/**` → notice

When you add a new top-level path prefix, you must add a route there.

**Auth / JWT.**
- AUTH-SERVICE signs RS256 tokens with `keys/private_key.pem`. It publishes the public key at `GET /api/v1/auth/.well-known/jwks.json`. Each token has an `aud` listing the services it may call (ORDER, PRODUCT, NOTICE).
- Every other service verifies tokens on its own. The gateway does no auth. The verification code is a set of near-identical classes copied into each service (`config/jwt` or `config/security`):
  - `JwksPublicKeyProvider` fetches the public key from JWKS.
  - `JwtTokenVerifier` checks issuer, audience = own `jwt.service`, and clock skew.
  - `TokenBlacklistChecker` rejects logged-out tokens (Redis key prefix `blacklist:`).
  - `JwtAuthenticationFilter` runs the checks above on each request.
  - `UserHeaderRequestWrapper` overwrites the `X-User-*` headers with values taken from the verified claims.

  A change to the JWT logic usually has to be repeated in product, order and notice.
- Controllers get the caller's identity from `@RequestHeader("X-User-Id")` etc. Those headers can be trusted only because of the wrapper.

**Order saga (choreography over Kafka).** Topic names and the retry/DLQ policy are defined in `be_service_order/.../config/KafkaConfig.java`:
1. Order creates the order and publishes `order.created`.
2. Product (`ProductKafkaConsumer` → `StockService`) reserves stock, then publishes `order.stock.reserved` or `order.stock.failed`.
3. Order consumes the stock result, then publishes `order.payment.success` or `order.payment.failed`.
4. Product consumes `order.payment.failed` to roll back the reserved stock.
5. Notice (`OrderEventNotificationListener`) consumes every saga topic and pushes per-user STOMP messages. It drops any message that has no `userId`.

Saga mechanics:
- Messages are keyed by `orderId` and sent as JSON **without type headers**. Each service keeps its own copy of the event DTOs (`event/`, `kafka/event/`) or parses into `Map`/raw strings.
- When you change an event's shape, update every producer and consumer copy.
- Order consumers use manual ack (`MANUAL_IMMEDIATE`) and retry 3× with a 2s backoff, then send the message to `order.dlq`.
- Topic names are hard-coded strings in product and notice, so they must stay in sync with `KafkaConfig`.

**Misc.**
- Product and order enable OpenFeign with static `url`s taken from `app.*-service.url`. Product's `FeignClientInterceptor` forwards the caller's auth header.
- Order creation is rate-limited by the Resilience4j `orderCreate` limiter.
- Auth and product have i18n messages in `resources/i18n/messages_{vi,en}.properties`.
- Schemas are managed by JPA `ddl-auto: update`; there are no migrations. Product seed data is in `resources/sql/data.sql`.
- `logging.file.path` is hard-coded to the absolute path `/Users/aidenphung/Documents/ShopDA/Log_BE/*`.
- Code comments and log messages are mostly in Vietnamese.
