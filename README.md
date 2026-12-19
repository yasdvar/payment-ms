# payment-ms

Ödənişləri idarə edən Spring Boot 3 mikroservisi (port **8082**, PostgreSQL **5433**). `account-ms` ilə yalnız OpenFeign vasitəsilə əlaqə saxlayır.

## Qaldırma əmri

Əvvəlcə `account-ms`-i qaldırın, sonra:

```bash
docker compose up --build -d
```

- **Swagger UI:** http://localhost:8082/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8082/v3/api-docs

## Test istifadəçiləri (token `account-ms` üzərindən alınır)

`POST http://localhost:8081/api/auth/login`
- Admin: `admin@bank.az` / `Admin123!`
- User: `elvin@bank.az` / `User123!` (hesab: `AZ0000000000000001`, AZN, 5000.00, ACTIVE)

## Əsas xüsusiyyətlər

- **OpenFeign** (`AccountClient`, `AccountClientConfig` — `@Configuration` annotasiyası olmadan)
- **RequestInterceptor** — `Authorization` (token relay) və `X-Request-Id` başlıqlarını ötürür
- **ErrorDecoder** — `account-ms` 4xx/5xx xətalarını JSON `message` sahəsi ilə exception-lara çevirir (`400`, `401`, `403`, `404`, `503`)
- **Bonuslar:**
  - `POST /api/accounts/by-number/{n}/debit` ilə balansın azalması
  - Resilience4j `@CircuitBreaker` + fallback (4xx xətaları circuit-i açmır)
  - Yalnız `AccountClient` üçün `Logger.Level.BASIC`
  - Flyway miqrasiyaları (`V1__init_schema.sql`, `V2__seed_data.sql` — 20 ödəniş)
  - `AccountErrorDecoderTest` unit test + **WireMock** `PaymentIntegrationTest`

## Testlər

```bash
./gradlew test bootJar
```
