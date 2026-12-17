-- LaundryTrack database. In phpMyAdmin: Import this file (XAMPP MySQL must be running).
CREATE DATABASE IF NOT EXISTS laundrytrack CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE laundrytrack;
SET FOREIGN_KEY_CHECKS=0;
DROP TABLE IF EXISTS inventory_usage, inventory, order_history, order_items, orders, users, services, customers;
SET FOREIGN_KEY_CHECKS=1;

CREATE TABLE customers (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  mobile VARCHAR(11) NOT NULL,
  address VARCHAR(200) NOT NULL DEFAULT '',
  active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE users (
  id INT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(120) NOT NULL UNIQUE,
  password_hash VARCHAR(200) NOT NULL,
  role ENUM('admin','customer') NOT NULL,
  name VARCHAR(100) NOT NULL,
  customer_id INT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (customer_id) REFERENCES customers(id)
);
CREATE TABLE services (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  unit ENUM('kg','piece') NOT NULL,
  price DECIMAL(10,2) NOT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1
);
CREATE TABLE orders (
  id INT AUTO_INCREMENT PRIMARY KEY,
  order_no VARCHAR(30) NOT NULL UNIQUE,
  customer_id INT NOT NULL,
  status ENUM('RECEIVED','WASHING','DRYING','FOLDING','READY','COMPLETED','CANCELLED') NOT NULL DEFAULT 'RECEIVED',
  pay ENUM('PAID','UNPAID') NOT NULL DEFAULT 'UNPAID',
  total DECIMAL(10,2) NOT NULL,
  qty DECIMAL(10,2) NOT NULL,
  receipt_no VARCHAR(30) NULL,
  paid_at VARCHAR(40) NULL,
  unpaid_reason VARCHAR(200) NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (customer_id) REFERENCES customers(id)
);
CREATE TABLE order_items (
  id INT AUTO_INCREMENT PRIMARY KEY,
  order_id INT NOT NULL,
  service_name VARCHAR(100) NOT NULL,
  qty DECIMAL(10,2) NOT NULL,
  price DECIMAL(10,2) NOT NULL,
  FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
);
CREATE TABLE order_history (
  id INT AUTO_INCREMENT PRIMARY KEY,
  order_id INT NOT NULL,
  text VARCHAR(300) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
);
CREATE TABLE inventory (
  id INT AUTO_INCREMENT PRIMARY KEY,
  item VARCHAR(100) NOT NULL,
  unit VARCHAR(30) NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  reorder INT NOT NULL DEFAULT 0
);
CREATE TABLE inventory_usage (
  id INT AUTO_INCREMENT PRIMARY KEY,
  inventory_id INT NOT NULL,
  qty INT NOT NULL,
  used_on VARCHAR(40) NOT NULL,
  FOREIGN KEY (inventory_id) REFERENCES inventory(id) ON DELETE CASCADE
);

-- Starting data. CHANGE the admin password before real use (admin123 is for testing only).
INSERT INTO customers (name,mobile,address) VALUES ('Maria Santos','09170000001','Binan'),('Juan Cruz','09170000002','Santa Rosa');
INSERT INTO users (email,password_hash,role,name,customer_id) VALUES
 ('admin','pbkdf2$65536$QOQD0AGqPXXepP9xnP5lGg==$Bnz51ZzHsWjYQWZcFI0K/wQU2ea6roITIDcT0E1rjEw=','admin','Shop Admin',NULL),
 ('maria@example.com','pbkdf2$65536$X/JQvRudmpEutpbhHb++Og==$Q2NTMwaDyo69/W1iWwVKHY95EB7Dko6Q603iYr79eJE=','customer','Maria Santos',1);
INSERT INTO services (name,unit,price) VALUES ('Wash, dry and fold','kg',45),('Dry cleaning','piece',150),('Comforter','kg',200);
INSERT INTO orders (order_no,customer_id,total,qty) VALUES ('LT-2026-00001',1,240,6),('LT-2026-00002',1,135,3);
INSERT INTO order_items (order_id,service_name,qty,price) VALUES (1,'Wash, dry and fold',6,45),(2,'Wash, dry and fold',3,45);
INSERT INTO inventory (item,unit,stock,reorder) VALUES ('Detergent','bottles',18,5),('Plastic bags','packs',3,5),('Softener','bottles',0,5);
