# Saladay server

The unified backend for the Saladay kiosk. It replaces the old `api/` app (JPA) and `admin/` app (MyBatis). Both used one shared MariaDB.

| | |
|---|---|
| Runtime | Java 25 (Gradle toolchain, auto-provisioned through foojay) |
| Framework | Spring Boot 4.2.0 (Web MVC, Data JPA / Hibernate 7.4, Validation, Security, Actuator) |
| Database | PostgreSQL 19 (`../compose.yaml`), migrations with Flyway 12 |
| Build | Gradle 9.9.3 wrapper (Groovy DSL) |
| API docs | springdoc-openapi 3.2.1, enabled in the `local` profile at `/swagger-ui.html` |
| Tests | JUnit 5, Spring MockMvcTester, Testcontainers 2 (skipped when Docker is unavailable) |

## Packages

```
com.saladay
├── common      config (security, CORS, storage, clock) and web (error handling)
├── domain      JPA entities and repositories shared by kiosk and admin
│   ├── menu      Category, Menu, MenuOption, MenuInventory
│   ├── member    Member (kiosk loyalty user)
│   ├── point     PointTransaction (ledger)
│   ├── discount  Discount
│   ├── order     Order, OrderItem, OrderItemOption, AppliedDiscount, OrderStatus
│   └── admin     AdminAccount
├── kiosk       public kiosk REST API (/api/**): menu, member, order (+ pricing), payment
└── admin       back office (/admin/**, Thymeleaf + form login): auth, menu, order
```

## Running locally

```powershell
# 1. Start PostgreSQL from the repository root
docker compose up -d

# 2. Start the server from server/
cd server
$env:GRADLE_USER_HOME = "$PWD\..\.cache\gradle"   # optional, keeps Gradle files inside the project
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

- Gradle runs on any JDK 17 or newer. The first build downloads JDK 25 automatically.
- Flyway applies `V1__init.sql` (schema), `V2__seed.sql` (sample menu), `V3__order_pickup_and_payment.sql` (pickup numbers, order name), `V4__admin_order_cancel.sql` (cancel reason, refunded amount) and `V5__seed_menus_with_photos.sql` (six more sample menus for the photos already in `uploads/menus`) on startup. Hibernate then runs with `ddl-auto: validate`, so the app won't start if an entity and the schema disagree.
- Endpoints (contract: `../docs/api-contract-step2.md`):
  - `GET http://localhost:8080/api/menus` returns categories with their menus, options and stock.
  - `/api/menus/all` is an alias kept for the current front-end.
  - `POST /api/members/identify`, `POST /api/orders/quote`, `POST /api/orders`, `GET /api/orders/{orderNumber}`, `POST /api/orders/{orderNumber}/cancel`, `POST /api/payments/toss/confirm`, `POST /api/payments/toss/fail`.
  - Payment confirm needs `TOSS_SECRET_KEY`; without it the endpoint answers 503 `PAYMENT_NOT_CONFIGURED`. In the `local` profile the server also reads `server/.env` (gitignored, `KEY=value` lines), so put `TOSS_SECRET_KEY=test_gsk_...` there.
  - `GET /actuator/health`
  - `/admin`: back office, form login against `admin_accounts` (local profile: first account `admin` / `admin`).
- Images are served from `STORAGE_ROOT` under `/files/**`. The DB stores relative paths such as `menus/bulgogi_salad.jpg`, and the API returns `/files/menus/bulgogi_salad.jpg`.

### Build and test

```powershell
.\gradlew.bat build
```

The `*IntegrationTest` classes need Docker. They share one `postgres:19-alpine` container (`PostgresContainerSupport`, singleton), run the Flyway migrations and boot the full context. Without Docker they are reported as skipped. Order, member and payment tests extend `KioskApiTestSupport`, which replaces the Toss API with a local JDK HTTP stub (`TossStubServer`, no real network) and creates its own menus and members per test. Unit tests (`PricingServiceTest`, `OrderStatusTest`, ...) and the web-slice test always run.

### Environment variables

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST` / `DB_PORT` | `localhost` / `5433` | PostgreSQL address (compose publishes `DB_PORT`) |
| `DB_NAME` | `saladay` | database name (also used by compose) |
| `DB_USERNAME` / `DB_PASSWORD` | `saladay` / `saladay` | credentials (also used by compose) |
| `SERVER_PORT` | `8080` | HTTP port |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | `admin` / unset (`admin` in `local`) | first ADMIN account, created (BCrypt) only while `admin_accounts` is empty; unset = none created |
| `STORAGE_ROOT` | `./uploads` | image directory on disk |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | comma-separated origins allowed for `/api/**` |
| `TOSS_SECRET_KEY` | (unset) | Toss Payments secret key; never logged. Unset = confirm answers 503 |
| `TOSS_API_BASE_URL` | `https://api.tosspayments.com` | Toss API base URL |
| `STORE_TIME_ZONE` | `Asia/Seoul` | business day for pickup numbers / order numbers |
| `ORDER_UNPAID_EXPIRY` | `30m` | CREATED orders older than this are cancelled |
| `ORDER_EXPIRY_JOB_ENABLED` / `ORDER_EXPIRY_JOB_INTERVAL` | `true` / `1m` | unpaid order expiry job |
| `API_DOCS_ENABLED` | `false` (`true` in `local`) | springdoc / Swagger UI |

## Schema decisions (V1__init.sql)

- **Types.** All ids are `bigint generated by default as identity`. Money is `integer` KRW. Timestamps are `timestamptz`, mapped to `Instant`. Enums are `varchar` with `CHECK` constraints, mapped with `@Enumerated(STRING)`.
- **Naming.** Table names are plural (`menus`, `order_items`, …). Every FK column is `<entity>_id`, every FK has an index, and constraints have explicit names (`uk_`, `ck_`, `ix_`).
- **Order flow.** The status column only allows `CREATED → PAID → COMPLETED | CANCELLED`, plus `CREATED → PAYMENT_FAILED | CANCELLED`. `OrderStatus` enforces the transitions in code. CHECK constraints require `paid_at`, `completed_at` and `cancelled_at` for the matching statuses.
- **Amounts.** Order amounts must add up: `payable = subtotal - discount - points_used`, enforced by a CHECK. Each order line must satisfy `line_total = (unit_price + options_price) * quantity - discount_amount`.
- **Snapshots.** Order lines keep `menu_name` and prices as they were at order time. The menu FK is `ON DELETE SET NULL`, so deleting a menu does not rewrite sales history.
- **Order item options.** The new `order_item_options` table records the selected options per line, so option sales can be counted.
- **Inventory.** `menu_inventories` uses `menu_id` as its primary key (exactly one row per menu). It has an optimistic-lock `version` and a `stock >= 0` check.
- **Points.** `point_transactions` is an append-only ledger with signed amounts (`EARN` > 0, `USE`/`EXPIRE` < 0, `ADJUST` ≠ 0). A real FK links it to `orders`, and the balance is `SUM(amount)`.
- **Discounts.** A CHECK keeps `target_type` consistent with `target_menu_id` / `target_category_id`. Percent discounts must be 1–100. Validity periods use `starts_at < ends_at`.
- **Admin accounts.** `admin_accounts` replaces `admin_users`. It has a `password_hash` column, a `role` CHECK (`ADMIN`, `MANAGER`) and an `enabled` flag.

### Old design flaws fixed

1. `OrderStatus` was copied from a shopping mall (`shippingPrepare`, `shippingComplete`, `exchangeRequest`, …). A kiosk never ships anything, and the admin statistics filtered on `shippingComplete`. It is replaced by the five-state kiosk flow above.
2. `menu_inventory.menu_id` was a plain, non-unique column. One menu could get several stock rows, and the code called `findByMenu` and took one of them. `menu_id` is now the primary key.
3. `orders_item` stored `original_price` / `discounted_price` with unclear semantics (per unit or per line?). Options existed only as a free-text `option_summary`. Lines now hold an explicit per-unit price snapshot and a line total, plus an `order_item_options` table.
4. `point.related_order_id` had no FK, and `point_amount` was unsigned with a separate `EARN`/`USING` type, which made balances error-prone. It is now a signed ledger with an FK to `orders`.
5. `discount.target_menu_id` / `target_category_id` had no FKs and nothing tied them to `target_type`. Both are now FKs, and a CHECK keeps them consistent.
6. `users` required name, gender, a `datetime` birth date and a delivery address, none of which a kiosk loyalty lookup needs. `members` requires only the phone number (digits only, unique). The address columns are gone and birth is a `date`.
7. There were no CHECK constraints at all (negative prices and stock were possible). Booleans were MariaDB `bit(1)`, and `create_at` was misspelled. Timestamps had no time zone.
8. The admin app used MySQL-only SQL (`information_schema.AUTO_INCREMENT`, `FROM DUAL`, `GROUP_CONCAT`, hard-coded `saladayDB.` schema names). Everything now goes through JPA, and admin statistics will use `@Query` or native PostgreSQL queries.
9. There was no dedicated file table. Admin read `menu.image_url` and uploaded over FTP. Images now live on local disk (`STORAGE_ROOT`) and the DB keeps only relative paths in `image_path` / `icon_path`.
10. `admin_users` was created by a hand-run script with no migration. It is now part of V1 as `admin_accounts`.

## Changes to the old `/api/menus/all` payload

The JSON shape is kept, with these differences:

- Field names stay `active`, `available`, `menuOptions[].default`, `menuOptions[].required`, `menuInventory`.
- The always-constant `menuOptions[].quantity` (always 1) and `priceImpact` (always 0) were removed. `maxQuantity` was added.
- `menuInventory.id` was removed, because the inventory is identified by `menuId`.
- `imageUrl` and `iconPath` are returned as URL paths (`/files/...`).
- Behaviour: inactive menus and menus outside their `visible_from` / `visible_until` window are left out. Sold-out menus are listed with `available: false` (the old API dropped them). Inactive categories and inactive options are left out.

## Ordering and payment (step 2)

Packages: `kiosk.member` (identify, point ledger), `kiosk.order` (quote / create / cancel / expiry, `pricing.PricingService`), `kiosk.payment` (Toss confirm / fail). Errors are `ProblemDetail` with a `code` property (`common.web.ErrorCode`).

### Pricing rules (`PricingService`, pure and unit tested)

- **Availability.** A menu is orderable if it is active, inside its visibility window, its category is active, it has an inventory row, it is not manually sold out and has stock. The summed quantity of a menu over all cart lines must not exceed its stock. Otherwise `MENU_UNAVAILABLE` (409, `menuId`).
- **Options.** Only active options of the line's menu, each at most once per line, quantity 1..`max_quantity` (`INVALID_OPTION`). Required options form one group per option type (SIZE: regular / large). Exactly one option of each required group must be sent. None gives `REQUIRED_OPTION_MISSING`, two give `INVALID_OPTION`. `optionsPrice` is per unit: sum of `extraPrice x option quantity`.
- **Discounts** (ported from the old api `DiscountService`). Candidates are active discounts inside `[starts_at, ends_at)` that target the menu (MENU id, CATEGORY id, or ALL), ordered by `priority` ascending, then id. If any candidate is non-stackable, only the first non-stackable one applies. Otherwise all stackable ones apply, in priority order. Each one is computed on the menu's base unit price (PERCENT rounds down to the won, FIXED_AMOUNT is its value), and the sum is capped at the unit price. Options are never discounted. Line discount = per-unit discount x quantity, and each applied discount is stored in `applied_discounts`.
- **Points.** Only members can use points. `pointsToUse` may not exceed the balance (ledger sum) or `subtotal - discount` (`INSUFFICIENT_POINTS`). The old api's "multiples of 1,000" and "minimum balance 3,000" rules were not ported, because the contract does not have them.
- **Earning** (old api `TossConfirmService`): 5 % of `payableAmount`, rounded down, expiring after 5 years (`app.order.point-earn-percent`, `point-validity`). Use and earn ledger rows are written only when the order becomes PAID, so cancelling an unpaid order has nothing to restore.

### Order life cycle

- `POST /api/orders` re-prices the cart, allocates the pickup number with an atomic upsert on `pickup_counters` (per business day in `Asia/Seoul`) and stores a CREATED order `SD<yyyyMMdd>-<pickup, 6 digits>`. Stock and points are untouched until PAID. If nothing is left to pay (points / discounts), the order is settled at once and returned as PAID (`payment_method` `POINT` or `FREE`).
- `OrderStatus`: `CREATED -> PAID | PAYMENT_FAILED | CANCELLED`, `PAID -> COMPLETED | CANCELLED`, `PAYMENT_FAILED -> CANCELLED` (kiosk closes a failed order). A failed order is never paid again: the kiosk creates a new one.
- **Expiry job** (`OrderExpiryJob`, every `1m`): one bulk update cancels CREATED orders older than 30 minutes. Orders whose confirm is in progress (payment key recorded, `updated_at` newer than the cutoff) are skipped. Partial index `ix_orders_created_unpaid`.

### Toss confirm (`PaymentService`)

1. Transaction 1 locks the order row briefly and checks that it exists, is CREATED (or already PAID with the same `paymentKey`, which returns 200), that the amount equals `payable_amount` (`AMOUNT_MISMATCH`, Toss not called) and that the point balance still covers `points_used`. It then records the payment key and touches `updated_at`.
2. No transaction is held during the HTTP call. `TossPaymentsClient` (`RestClient` + JDK `HttpClient`, connect 3 s / read 15 s) sends `Basic base64(secretKey:)` and `Idempotency-Key: <orderNumber>`. 2xx, or the Toss code `ALREADY_PROCESSED_PAYMENT`, means approved. Any other 4xx means rejected. Network errors, timeouts and 5xx answer 502 `PAYMENT_GATEWAY_ERROR`, leave the order CREATED, and can be retried.
3. Transaction 2 takes `SELECT ... FOR UPDATE` on the order and re-checks the state. Approved: it locks the member, writes the USE / EARN ledger rows, locks the inventory rows in menu id order and decrements them, then marks the order PAID. Rejected: the order becomes PAYMENT_FAILED with `"[code] message"`, and the API answers 402 `PAYMENT_REJECTED` with `tossCode`. Concurrent duplicate confirms queue on the row lock, so the second one sees PAID and returns it. Stock and points are applied exactly once (tested with 4 parallel confirms).
- If stock ran out between ordering and approval, the order stays PAID, stock stops at 0 and a `STOCK_SHORTAGE` warning is logged for the admin. If Toss approves an order that was cancelled in the meantime, `PAYMENT_APPROVED_ON_CLOSED_ORDER` is logged as an error (it needs a manual refund).

## Admin back office (stage 3)

Server-rendered Thymeleaf pages under `/admin/**` with an own stylesheet (`static/admin/assets/admin.css`, no third-party template; the old Mazer-based screens in `../admin/` were not reused). Pages: dashboard (today's counts, PAID orders waiting for hand-over, low stock; refreshes every 30 s), orders (filters: business day range, status, pickup / order number; detail; complete; refund), menus with options and image, stock, categories.

- **Login.** `AdminUserDetailsService` reads `admin_accounts`; roles `ADMIN` and `MANAGER` both get `/admin/**`. Passwords are `{bcrypt}` hashes (`PasswordEncoderFactories` delegating encoder). No hash lives in a migration: `AdminAccountInitializer` creates the first ADMIN from `ADMIN_USERNAME` / `ADMIN_PASSWORD` when the table is empty. Session + CSRF (Thymeleaf adds the token to every form). Forms use Post/Redirect/Get; business errors (`ApiException`) become a flash message on the page the form came from (`AdminWebAdvice`).
- **Images.** `ImageStorage` writes to `STORAGE_ROOT/menus/<uuid>.<ext>`, type decided by magic bytes (JPG/PNG/GIF/WEBP, max 5 MB, `INVALID_IMAGE` otherwise). The DB keeps only the relative path; `/files/**` serves it. A new file is removed again if the transaction rolls back; a replaced / removed / deleted menu's old file is removed after commit.
- **Menus.** Create (with start stock), edit, hide (`active`), delete (options and stock row go with it; past orders keep their snapshot with `menu_id = null`). Options are added and edited inline. Stock screen sets the counted quantity, alert threshold and manual sold-out flag.
- **Complete.** `PAID -> COMPLETED` under a row lock; a repeated click is a no-op.
- **Refund** (`OrderRefundService`, PAID only). Same shape as confirm: tx 1 locks and checks the order, then `TossPaymentsClient.cancel` calls `POST /v1/payments/{paymentKey}/cancel` with `Idempotency-Key: cancel-<orderNumber>` outside any transaction (`ALREADY_CANCELED_PAYMENT` counts as cancelled, other 4xx = `REFUND_REJECTED`, network / 5xx = `PAYMENT_GATEWAY_ERROR`, order stays PAID and can be retried). Tx 2 locks the order again and, if still PAID, writes one `ADJUST` ledger row that cancels the order's net point effect (use + earn), puts the stock back and stores `cancel_reason` / `refunded_amount`. Orders paid entirely with points skip Toss. If the order became COMPLETED while Toss was refunding, `REFUND_ON_NON_PAID_ORDER` is logged for manual follow-up.

Tests: `AdminLoginIntegrationTest`, `AdminMenuIntegrationTest`, `AdminOrderIntegrationTest` (`AdminTestSupport`; `TossStubServer` also stubs the cancel API; uploads go to `build/test-uploads`).

## Sales statistics (stage 4)

`/admin/stats` (`AdminStatsService`, `SalesStatsRepository`: native PostgreSQL aggregates with interface projections, quoted camelCase aliases). Sales are PAID + COMPLETED orders by `business_date`, counted at `payable_amount`; paid-then-cancelled orders are reported as refunds (`refunded_amount`), discount and points used are shown separately. Charts: day / week (ISO Monday) / month trend with empty buckets filled with 0, top 15 menus by quantity (grouped by the `menu_name` snapshot, line totals before points), payment method, weekday, hour of payment in `STORE_TIME_ZONE`. Default period is the last 7 days, at most 3 years per query. Plain CSS bars, no chart library. Tested in `AdminStatsIntegrationTest` with orders inserted on past business days.

## Stage 5 (deferred items)

- **Discounts** `/admin/discounts` (`AdminDiscountService`): PERCENT 1..100 / FIXED_AMOUNT, target ALL / CATEGORY / MENU, optional period entered in store local time, priority, stackable. `DiscountForm.validate` mirrors the `ck_discounts_*` constraints; `Discount.update` enforces them again. Deleting keeps past `applied_discounts` (FK set null).
- **Admin accounts** `/admin/accounts` (role ADMIN only, `SecurityConfig`): create (BCrypt, 8..72 chars), role / enabled, password reset; no self-demotion and always one enabled ADMIN (`LAST_ADMIN`). `/admin/password` changes your own password after checking the current one. Disabling an account does not end a session that is already logged in.
- **Members and points** `/admin/members`: masked phone numbers (search by full number or last digits), ledger, recent orders, manual `ADJUST` (source ADMIN, reason + admin name, never below a zero balance, positive grants do not expire).
- **Point expiry** (`PointExpiryService`, `PointExpiryJob` daily at `app.point.expiry-cron`, default `0 0 4 * * *` store time, off with `app.point.expiry-job-enabled=false`): first-expiring-first-used. Due = expired grants - everything taken out (USE, EXPIRE, negative ADJUST), capped at the balance, written as one `EXPIRE` row under the member lock; idempotent.
- **New order alert**: `OrderSettlementService` publishes `OrderPaidEvent`; `AdminEventBroadcaster` sends it after commit as SSE `order-paid` on `/admin/events`. Every admin page shows a toast and beeps; the dashboard reloads.
- **SMS** stays out: there is no "ready for pickup" state to notify on, it needs a provider contract, and the old endpoint let anyone send to any number.

Tests: `AdminStage5IntegrationTest`.

## Not done yet

Refunding COMPLETED orders, partial refunds, and automatic Toss refunds for the rare "approved after cancel" case.
