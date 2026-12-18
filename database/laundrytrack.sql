-- LaundryTrack database: the 10 tables of the ERD (SRS Figure 5 and section 7.4).
-- phpMyAdmin: Import this file (XAMPP MySQL must be running).
-- WARNING: importing it again DELETES all LaundryTrack data and puts back the sample data.
CREATE DATABASE IF NOT EXISTS laundrytrack CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE laundrytrack;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS=0;
DROP TABLE IF EXISTS supply_usage, inventory_items, sms_logs, payments, order_status_history, order_items, orders, services, customers, users;
DROP TABLE IF EXISTS inventory_usage, inventory, order_history; -- table names used before the SRS layout
SET FOREIGN_KEY_CHECKS=1;

-- Columns marked [+] are not drawn in the ERD, but another part of the SRS needs them.

CREATE TABLE users (
  user_id INT AUTO_INCREMENT PRIMARY KEY,
  full_name VARCHAR(120) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  mobile_no VARCHAR(20) NULL,
  password_hash VARCHAR(100) NOT NULL,               -- bcrypt, cost 10 or higher (NFR-03)
  role ENUM('admin_staff','customer') NOT NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE customers (
  customer_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NULL UNIQUE,                           -- NULL = walk-in customer without an account (FR-03)
  full_name VARCHAR(120) NOT NULL,
  mobile_no VARCHAR(20) NULL,
  address VARCHAR(255) NULL,
  consent_at DATETIME NULL,                          -- [+] data privacy consent (FR-01, NFR-07)
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(user_id),
  INDEX idx_customers_name (full_name),
  INDEX idx_customers_mobile (mobile_no)
) ENGINE=InnoDB;

CREATE TABLE services (
  service_id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  unit ENUM('kg','piece') NOT NULL,
  price DECIMAL(10,2) NOT NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1
) ENGINE=InnoDB;

CREATE TABLE orders (
  order_id INT AUTO_INCREMENT PRIMARY KEY,
  order_no VARCHAR(20) NOT NULL UNIQUE,              -- LO-YYYY-00001
  customer_id INT NOT NULL,
  created_by INT NOT NULL,
  status ENUM('Received','Washing','Drying','Folding','Ready for Pickup','Completed','Cancelled') NOT NULL DEFAULT 'Received',
  payment_status ENUM('Unpaid','Paid') NOT NULL DEFAULT 'Unpaid',
  total_amount DECIMAL(10,2) NOT NULL,
  pickup_date DATETIME NULL,                         -- set when the customer claims the laundry (Completed)
  remarks VARCHAR(255) NULL,                         -- [+] input of Create order (3.2)
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (customer_id) REFERENCES customers(customer_id),
  FOREIGN KEY (created_by) REFERENCES users(user_id),
  INDEX idx_orders_status (status),
  INDEX idx_orders_created (created_at)
) ENGINE=InnoDB;

CREATE TABLE order_items (
  item_id INT AUTO_INCREMENT PRIMARY KEY,
  order_id INT NOT NULL,
  service_id INT NOT NULL,
  quantity DECIMAL(10,2) NOT NULL,
  unit_price DECIMAL(10,2) NOT NULL,                 -- price at the time of the order (FR-10)
  subtotal DECIMAL(10,2) NOT NULL,
  FOREIGN KEY (order_id) REFERENCES orders(order_id),
  FOREIGN KEY (service_id) REFERENCES services(service_id)
) ENGINE=InnoDB;

CREATE TABLE order_status_history (
  history_id INT AUTO_INCREMENT PRIMARY KEY,
  order_id INT NOT NULL,
  status ENUM('Received','Washing','Drying','Folding','Ready for Pickup','Completed','Cancelled') NOT NULL,
  updated_by INT NOT NULL,                           -- who made the change (FR-19)
  remarks VARCHAR(255) NULL,                         -- the reason when cancelled (FR-16)
  changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (order_id) REFERENCES orders(order_id),
  FOREIGN KEY (updated_by) REFERENCES users(user_id)
) ENGINE=InnoDB;

CREATE TABLE payments (
  payment_id INT AUTO_INCREMENT PRIMARY KEY,
  receipt_no VARCHAR(20) NOT NULL UNIQUE,            -- [+] OR-YYYY-00001 (1.4, 7.4)
  order_id INT NOT NULL,
  method ENUM('cash') NOT NULL DEFAULT 'cash',
  amount DECIMAL(10,2) NOT NULL,
  status ENUM('Unpaid','Paid') NOT NULL DEFAULT 'Paid',
  status_reason VARCHAR(255) NULL,                   -- [+] "with a reason" (7.3)
  recorded_by INT NOT NULL,                          -- [+] who confirmed the payment (NFR-06)
  paid_at DATETIME NOT NULL,
  FOREIGN KEY (order_id) REFERENCES orders(order_id),
  FOREIGN KEY (recorded_by) REFERENCES users(user_id),
  INDEX idx_payments_paid_at (paid_at)
) ENGINE=InnoDB;

CREATE TABLE sms_logs (
  sms_id INT AUTO_INCREMENT PRIMARY KEY,
  order_id INT NOT NULL,
  mobile_no VARCHAR(20) NULL,
  message VARCHAR(480) NOT NULL,
  provider_msg_id VARCHAR(100) NULL,
  status ENUM('pending','sent','failed') NOT NULL DEFAULT 'pending',
  retry_count INT NOT NULL DEFAULT 0,                -- up to 3 retries, 5 minutes apart (NFR-09)
  sent_at DATETIME NULL,
  last_attempt_at DATETIME NULL,                     -- [+] needed for the 5 minute wait
  last_error VARCHAR(255) NULL,                      -- [+] why it was not sent
  FOREIGN KEY (order_id) REFERENCES orders(order_id),
  INDEX idx_sms_retry (status, last_attempt_at)
) ENGINE=InnoDB;

CREATE TABLE inventory_items (
  item_id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  unit VARCHAR(30) NOT NULL,
  stock_qty DECIMAL(10,2) NOT NULL DEFAULT 0,
  reorder_level DECIMAL(10,2) NOT NULL DEFAULT 0,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE supply_usage (
  usage_id INT AUTO_INCREMENT PRIMARY KEY,
  item_id INT NOT NULL,
  recorded_by INT NOT NULL,
  qty_used DECIMAL(10,2) NOT NULL,
  used_at DATE NOT NULL,
  FOREIGN KEY (item_id) REFERENCES inventory_items(item_id),
  FOREIGN KEY (recorded_by) REFERENCES users(user_id)
) ENGINE=InnoDB;

-- Sample data. CHANGE these passwords before real use.
--   Admin:    admin@laundrytrack.local / admin123
--   Customer: maria@example.com        / maria1234
INSERT INTO users (user_id,full_name,email,mobile_no,password_hash,role) VALUES
 (1,'Shop Admin','admin@laundrytrack.local',NULL,'$2a$10$e79k0SSj.wGkIGDApxzSJ.GZimv8TGj0pjeyk8IeGNZFp.m6rW.R.','admin_staff'),
 (2,'Maria Santos','maria@example.com','09170000001','$2a$10$EpnI7YKa9QEQLgYQgnems.c6JgQhwz1PRCAw9Ot9tvMPKqQ9dhgCi','customer');
INSERT INTO customers (customer_id,user_id,full_name,mobile_no,address,consent_at) VALUES
 (1,2,'Maria Santos','09170000001','Binan',NOW()),
 (2,NULL,'Juan Cruz','09170000002','Santa Rosa',NULL);
INSERT INTO services (service_id,name,unit,price) VALUES
 (1,'Wash, dry and fold','kg',45),(2,'Dry cleaning','piece',150),(3,'Comforter','kg',200);
INSERT INTO orders (order_id,order_no,customer_id,created_by,total_amount) VALUES
 (1,CONCAT('LO-',YEAR(NOW()),'-00001'),1,2,270),(2,CONCAT('LO-',YEAR(NOW()),'-00002'),1,2,135);
INSERT INTO order_items (order_id,service_id,quantity,unit_price,subtotal) VALUES (1,1,6,45,270),(2,1,3,45,135);
INSERT INTO order_status_history (order_id,status,updated_by) VALUES (1,'Received',2),(2,'Received',2);
INSERT INTO inventory_items (name,unit,stock_qty,reorder_level) VALUES
 ('Detergent','bottles',18,5),('Plastic bags','packs',3,5),('Softener','bottles',0,5);
