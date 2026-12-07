-- =====================================================================
-- Step 2: server driven ordering and payment
--   * orders.business_date + orders.pickup_number: per store-day pickup number
--     (unique per day), allocated from pickup_counters with an atomic upsert.
--   * orders.order_name: "<first menu> 외 N건", sent to Toss as orderName.
--   * Partial index for the unpaid order expiry job.
-- =====================================================================

CREATE TABLE pickup_counters (
    business_date date    PRIMARY KEY,
    last_number   integer NOT NULL,
    CONSTRAINT ck_pickup_counters_last_number CHECK (last_number > 0)
);

ALTER TABLE orders
    ADD COLUMN business_date date,
    ADD COLUMN pickup_number integer,
    ADD COLUMN order_name    varchar(120);

-- Backfill rows created before this migration (none are expected; kept for safety).
WITH numbered AS (
    SELECT id,
           (created_at AT TIME ZONE 'Asia/Seoul')::date AS d,
           row_number() OVER (PARTITION BY (created_at AT TIME ZONE 'Asia/Seoul')::date ORDER BY id) AS n
    FROM orders
)
UPDATE orders o
SET business_date = numbered.d,
    pickup_number = numbered.n,
    order_name    = coalesce(
        (SELECT oi.menu_name FROM order_items oi WHERE oi.order_id = o.id ORDER BY oi.id LIMIT 1), '주문')
FROM numbered
WHERE numbered.id = o.id;

INSERT INTO pickup_counters (business_date, last_number)
SELECT business_date, max(pickup_number) FROM orders GROUP BY business_date;

ALTER TABLE orders
    ALTER COLUMN business_date SET NOT NULL,
    ALTER COLUMN pickup_number SET NOT NULL,
    ALTER COLUMN order_name    SET NOT NULL,
    ADD CONSTRAINT uk_orders_business_date_pickup_number UNIQUE (business_date, pickup_number),
    ADD CONSTRAINT ck_orders_pickup_number CHECK (pickup_number > 0);

-- The expiry job scans only unpaid orders by age.
CREATE INDEX ix_orders_created_unpaid ON orders (created_at) WHERE status = 'CREATED';
