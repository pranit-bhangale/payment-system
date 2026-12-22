# Payment System (Runtime Multi-Gateway + Webhooks)

A Spring Boot 4 / Java 25 payment system supporting runtime gateway switching (**Razorpay** and **Stripe**), idempotent payment creation, signed webhook ingestion, optimistic locking, and transactional outbox events—designed with **SOLID principles** and clean **Controller → Service → Repository** layering.

---

## Architecture Highlights

- **Strategy + Factory/Registry**: `PaymentGateway`, `WebhookProcessor`, and `WebhookEventHandler` beans are auto-discovered by Spring into `EnumMap` registries (`O(1)` lookup, zero `if/else` chains).
- **Adapter Pattern**: Vendor-specific Razorpay/Stripe APIs and webhook payloads are normalized into domain records (`GatewayPaymentRequest`, `GatewayPaymentResponse`, `NormalizedWebhookEvent`).
- **Chain of Responsibility (Runtime Routing)**: `CompositeGatewayRouter` resolves the gateway in order:
  1. `ExplicitGatewayRouter` (caller specifies `RAZORPAY` or `STRIPE`)
  2. `CurrencyBasedRouter` (matches enabled gateways in `gateway_configs` by priority)
  3. `DatabaseDefaultRouter` (highest-priority enabled gateway)
- **State Machine**: `PaymentStateMachine` enforces valid lifecycle transitions (`CREATED → PENDING → AUTHORIZED → CAPTURED → REFUND_PENDING → REFUNDED`) and safely ignores out-of-order/duplicate webhooks.
- **Idempotency & Outbox**: `Idempotency-Key` header prevents duplicate charges; `(gateway_type, external_event_id)` unique constraint deduplicates webhooks; `outbox_events` stores domain events transactionally.
- **Builder Pattern**: Entities, domain records, and response DTOs use Lombok `@Builder`.

---

## Prerequisites

- **Java 25**
- **PostgreSQL 14+**
- Razorpay and/or Stripe **test-mode** API keys (optional if you only want to run unit tests or inspect the UI)

---

## 1. Configure PostgreSQL

Create a database named `payment_system`:

```sql
CREATE DATABASE payment_system;
```

Flyway runs `src/main/resources/db/migration/V1__init_payment_schema.sql` automatically on startup and seeds `gateway_configs` with `RAZORPAY` (priority `10`, `INR`) and `STRIPE` (priority `20`, `USD,EUR,GBP,INR`).

---

## 2. Configure Secrets (Environment Variables)

All credentials are read from environment variables in `src/main/resources/application.yaml` (never hardcode real secrets in git).

| Variable | Default (dev placeholder) | Description |
| :--- | :--- | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/payment_system` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `postgres` | Database user |
| `DB_PASSWORD` | `postgres` | Database password |
| `RAZORPAY_ENABLED` | `true` | Enable/disable Razorpay adapter config |
| `RAZORPAY_BASE_URL` | `https://api.razorpay.com/v1` | Razorpay API base URL |
| `RAZORPAY_KEY_ID` | `rzp_test_placeholder` | Razorpay Key ID (from Dashboard → Settings → API Keys) |
| `RAZORPAY_KEY_SECRET` | `rzp_secret_placeholder` | Razorpay Key Secret |
| `RAZORPAY_WEBHOOK_SECRET` | `rzp_webhook_secret_placeholder` | Secret configured on your Razorpay Webhook |
| `STRIPE_ENABLED` | `true` | Enable/disable Stripe adapter config |
| `STRIPE_BASE_URL` | `https://api.stripe.com/v1` | Stripe API base URL |
| `STRIPE_SECRET_KEY` | `sk_test_placeholder` | Stripe Secret Key (`sk_test_...`) |
| `STRIPE_WEBHOOK_SECRET` | `whsec_placeholder` | Stripe Webhook Signing Secret (`whsec_...`) |

### Setting Secrets in Windows PowerShell (current session)

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/payment_system"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="your_db_password"

$env:RAZORPAY_KEY_ID="rzp_test_xxxxxxxxxxxx"
$env:RAZORPAY_KEY_SECRET="your_razorpay_key_secret"
$env:RAZORPAY_WEBHOOK_SECRET="your_razorpay_webhook_secret"

$env:STRIPE_SECRET_KEY="sk_test_xxxxxxxxxxxx"
$env:STRIPE_WEBHOOK_SECRET="whsec_xxxxxxxxxxxx"
```

### Setting Secrets in Linux / macOS (bash/zsh)

```bash
export DB_URL="jdbc:postgresql://localhost:5432/payment_system"
export DB_USERNAME="postgres"
export DB_PASSWORD="your_db_password"

export RAZORPAY_KEY_ID="rzp_test_xxxxxxxxxxxx"
export RAZORPAY_KEY_SECRET="your_razorpay_key_secret"
export RAZORPAY_WEBHOOK_SECRET="your_razorpay_webhook_secret"

export STRIPE_SECRET_KEY="sk_test_xxxxxxxxxxxx"
export STRIPE_WEBHOOK_SECRET="whsec_xxxxxxxxxxxx"
```

### IntelliJ IDEA

Open **Run → Edit Configurations → PaymentSystemApplication → Environment variables** and paste the `KEY=VALUE` pairs separated by `;`.

> **Tip:** To verify webhook signatures locally without real gateway keys, set `RAZORPAY_WEBHOOK_SECRET` and `STRIPE_WEBHOOK_SECRET` to any test strings and enter the same value in the UI **Webhook Tester** tab.

---

## 3. Run the Application

```powershell
.\gradlew.bat bootRun
```

(On Linux/macOS: `./gradlew bootRun`)

Once started, open the built-in console UI in your browser:

**http://localhost:8080/**

The static UI (`src/main/resources/static/`) includes:
- **Payments** — create payments (auto-route or pick Razorpay/Stripe), inspect status by UUID, and initiate refunds.
- **Gateways** — enable/disable gateways, change routing priority, and edit supported currencies at runtime.
- **Webhook Tester** — signs Razorpay (`X-Razorpay-Signature`) or Stripe (`Stripe-Signature`) payloads with HMAC-SHA256 in the browser and posts them to `/api/v1/webhooks/{gateway}`.

---

## 4. Run Tests

Unit tests (no database required):

```powershell
.\gradlew.bat test --tests "org.banking.payment.domain.*" --tests "org.banking.payment.application.*" --tests "org.banking.payment.infrastructure.*"
```

Full test suite (requires running PostgreSQL for `contextLoads`):

```powershell
.\gradlew.bat test
```

---

## 5. Key API Endpoints

| Method | Endpoint | Purpose |
| :--- | :--- | :--- |
| `POST` | `/api/v1/payments` | Create payment (supports `Idempotency-Key` header) |
| `GET` | `/api/v1/payments/{paymentId}` | Fetch payment status |
| `POST` | `/api/v1/payments/{paymentId}/refunds` | Initiate full or partial refund |
| `POST` | `/api/v1/webhooks/{gateway}` | Receive signed webhook (`RAZORPAY` or `STRIPE`) |
| `GET` | `/api/v1/admin/gateways` | List runtime gateway configurations |
| `PATCH` | `/api/v1/admin/gateways/{gateway}` | Toggle/re-prioritize gateway at runtime |

### Example: Create Payment (Auto-Route)

```bash
curl -X POST http://localhost:8080/api/v1/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: order-1001-attempt-1" \
  -d '{
    "merchantOrderId": "ORD-1001",
    "amountMinor": 50000,
    "currency": "INR",
    "country": "IN",
    "description": "Demo checkout"
  }'
```

### Example: Switch Gateway Priority at Runtime

```bash
curl -X PATCH http://localhost:8080/api/v1/admin/gateways/STRIPE \
  -H "Content-Type: application/json" \
  -d '{"enabled": true, "priority": 5, "supportedCurrencies": "USD,EUR,GBP,INR"}'
```

---

## Local Webhook Forwarding

- **Stripe CLI:** `stripe listen --forward-to http://localhost:8080/api/v1/webhooks/STRIPE`
- **Razorpay:** Expose `http://localhost:8080` via ngrok/Cloudflare Tunnel and point your webhook URL to `<tunnel-url>/api/v1/webhooks/RAZORPAY`.
