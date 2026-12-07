-- =====================================================================
-- Step 3: admin back office
--   * orders.cancel_reason: why an admin cancelled / refunded a paid order.
--   * orders.refunded_amount: amount refunded through Toss (0 when nothing was charged).
-- Admin accounts are NOT seeded here (no password hash in version control):
-- AdminAccountInitializer creates the first account from ADMIN_USERNAME / ADMIN_PASSWORD
-- when admin_accounts is empty.
-- =====================================================================

ALTER TABLE orders
    ADD COLUMN cancel_reason   varchar(200),
    ADD COLUMN refunded_amount integer NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_orders_refunded_amount CHECK (refunded_amount >= 0 AND refunded_amount <= payable_amount);

CREATE INDEX ix_orders_business_date ON orders (business_date, pickup_number);
