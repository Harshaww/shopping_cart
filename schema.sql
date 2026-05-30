-- Create and use database
CREATE DATABASE IF NOT EXISTS shopping_db;
USE shopping_db;

-- 1. CUSTOMER
CREATE TABLE Customer (
    customer_id    INT PRIMARY KEY AUTO_INCREMENT,
    name           VARCHAR(100) NOT NULL,
    email          VARCHAR(100) UNIQUE NOT NULL,
    wallet_balance DECIMAL(10, 2) NOT NULL DEFAULT 0.00
);

-- 2. PRODUCT
CREATE TABLE Product (
    product_id  INT PRIMARY KEY AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    price       DECIMAL(10, 2) NOT NULL,
    stock_count INT NOT NULL DEFAULT 0
);

-- 3. CART (one per customer)
CREATE TABLE Cart (
    cart_id      INT PRIMARY KEY AUTO_INCREMENT,
    customer_id  INT NOT NULL UNIQUE,
    created_date DATE NOT NULL DEFAULT (CURRENT_DATE),
    FOREIGN KEY (customer_id) REFERENCES Customer(customer_id)
);

-- 4. CART_ITEM
CREATE TABLE Cart_Item (
    cart_item_id INT PRIMARY KEY AUTO_INCREMENT,
    cart_id      INT NOT NULL,
    product_id   INT NOT NULL,
    quantity     INT NOT NULL,
    FOREIGN KEY (cart_id)    REFERENCES Cart(cart_id),
    FOREIGN KEY (product_id) REFERENCES Product(product_id),
    UNIQUE (cart_id, product_id)
);

-- 5. BILL
CREATE TABLE Bill (
    bill_id      INT PRIMARY KEY AUTO_INCREMENT,
    customer_id  INT NOT NULL,
    bill_date    DATE NOT NULL DEFAULT (CURRENT_DATE),
    total_amount DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (customer_id) REFERENCES Customer(customer_id)
);

-- 6. BILL_ITEM (composition with Bill)
CREATE TABLE Bill_Item (
    bill_item_id INT PRIMARY KEY AUTO_INCREMENT,
    bill_id      INT NOT NULL,
    product_id   INT NOT NULL,
    quantity     INT NOT NULL,
    unit_price   DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (bill_id)    REFERENCES Bill(bill_id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES Product(product_id)
);

-- Sample Data
INSERT INTO Customer (name, email, wallet_balance) VALUES
('Alice Kumar', 'alice@email.com', 5000.00),
('Bob Sharma',  'bob@email.com',   2000.00);

INSERT INTO Product (name, price, stock_count) VALUES
('Laptop',   75000.00, 5),
('Mouse',      499.00, 20),
('Keyboard',  2999.00, 15),
('USB Hub',    899.00, 30);

-- Create a cart for each customer
INSERT INTO Cart (customer_id) VALUES (1), (2);
