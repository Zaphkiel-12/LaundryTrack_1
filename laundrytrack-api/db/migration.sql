-- LaundryTrack API compatibility migration
-- Target: the EXISTING `laundrytrack` database used by the Java project.
-- Back up the database before running this file. Run it once only.
-- This migration preserves the existing tables and records; it does not DROP or rename tables.

USE laundrytrack;

-- USERS: preserve `name` and `customer_id` for the Java application.
ALTER TABLE users
  MODIFY COLUMN email VARCHAR(150) NOT NULL,
  MODIFY COLUMN name VARCHAR(120) NOT NULL,
  MODIFY COLUMN role ENUM('admin','customer','staff') NOT NULL,
  ADD COLUMN is_active TINYINT(1) NOT NULL DEFAULT 1;

-- CUSTOMERS: preserve legacy column names; the API maps them to its response names.
ALTER TABLE customers
  MODIFY COLUMN name VARCHAR(120) NOT NULL,
  MODIFY COLUMN mobile VARCHAR(20) NULL,
  MODIFY COLUMN address VARCHAR(255) NULL,
  ADD COLUMN consent_given TINYINT(1) NOT NULL DEFAULT 0,
  ADD COLUMN consent_at DATETIME NULL;

-- ORDERS: keep legacy status, pay, and total columns. API maps status values at the boundary.
ALTER TABLE orders
  ADD COLUMN remarks VARCHAR(255) NULL,
  ADD COLUMN cancel_reason VARCHAR(255) NULL,
  ADD COLUMN created_by INT NULL,
  ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

-- ORDER HISTORY: retain `text` and `created_at` used by the Java application.
ALTER TABLE order_history
  ADD COLUMN status VARCHAR(30) NULL,
  ADD COLUMN remarks VARCHAR(255) NULL,
  ADD COLUMN changed_by INT NULL;

-- INVENTORY: retain item/stock/reorder column names; permit fractional quantities.
ALTER TABLE inventory
  MODIFY COLUMN stock DECIMAL(10,2) NOT NULL,
  MODIFY COLUMN reorder DECIMAL(10,2) NOT NULL,
  ADD COLUMN active TINYINT(1) NOT NULL DEFAULT 1;

-- INVENTORY USAGE: retain inventory_id, qty and used_on for the Java application.
ALTER TABLE inventory_usage
  MODIFY COLUMN qty DECIMAL(10,2) NOT NULL,
  ADD COLUMN recorded_by INT NULL;

-- Payments did not exist in the legacy schema.
CREATE TABLE IF NOT EXISTS payments (
  id INT AUTO_INCREMENT PRIMARY KEY,
  receipt_no VARCHAR(20) NOT NULL UNIQUE,
  order_id INT NOT NULL,
  amount DECIMAL(10,2) NOT NULL,
  method ENUM('cash') NOT NULL DEFAULT 'cash',
  payment_date DATETIME NOT NULL,
  status ENUM('Paid','Unpaid') NOT NULL DEFAULT 'Paid',
  status_reason VARCHAR(255) NULL,
  recorded_by INT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_payments_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- SMS audit/retry log did not exist in the legacy schema.
CREATE TABLE IF NOT EXISTS sms_logs (
  id INT AUTO_INCREMENT PRIMARY KEY,
  order_id INT NULL,
  customer_id INT NULL,
  mobile_number VARCHAR(20) NULL,
  message VARCHAR(480) NOT NULL,
  status ENUM('sent','pending','failed') NOT NULL DEFAULT 'pending',
  attempts INT NOT NULL DEFAULT 0,
  provider_message_id VARCHAR(100) NULL,
  last_error VARCHAR(255) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_attempt_at DATETIME NULL,
  INDEX idx_sms_status_attempt (status, last_attempt_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- End of one-time migration.
