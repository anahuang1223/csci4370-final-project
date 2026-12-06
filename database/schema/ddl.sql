-- Database: dbfinalproject
create database if not exists dbfinalproject;

use dbfinalproject;

-- User
create table Users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    username VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Receipts
create table Receipts (
    receipt_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'PROCESSED', 'FAILED', 'APPROVED')),
    uploaded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) references Users(user_id) on delete cascade
);

-- User Products
-- Manually added products have a NULL receipt_id.
-- Deleting a receipt preserves inventory.
-- The service must verify that the receipt and product have the same owner.
create table User_Products (
    user_product_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    product_name VARCHAR(500) NOT NULL,
    brand VARCHAR(255),
    model_number VARCHAR(255),
    upc VARCHAR(32),
    added_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    receipt_id INT,
    FOREIGN KEY (user_id) references Users(user_id) on delete cascade,
    FOREIGN KEY (receipt_id) references Receipts(receipt_id) on delete set null
);

-- Recalls
-- Preserve the official CPSC RecallID rather than generating a new ID.
create table Recalls (
    recall_id INT PRIMARY KEY,
    recall_number VARCHAR(20),
    recall_date DATE,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    official_url VARCHAR(2048),
    consumer_contact TEXT
);

-- Recall Products
create table Recall_Products (
    recall_product_id INT AUTO_INCREMENT PRIMARY KEY,
    recall_id INT NOT NULL,
    product_name VARCHAR(500),
    description TEXT,
    product_type VARCHAR(100),
    category_id VARCHAR(20),
    number_of_units VARCHAR(500),
    FOREIGN KEY (recall_id) references Recalls(recall_id) on delete cascade
);

-- Manufacturers
create table Manufacturers (
    manufacturer_id INT AUTO_INCREMENT PRIMARY KEY,
    manufacturer_name VARCHAR(255) NOT NULL UNIQUE
);

-- Recall Manufacturers
create table Recall_Manufacturers (
    recall_id INT NOT NULL,
    manufacturer_id INT NOT NULL,
    PRIMARY KEY (recall_id, manufacturer_id),
    FOREIGN KEY (recall_id) references Recalls(recall_id) on delete cascade,
    FOREIGN KEY (manufacturer_id) references Manufacturers(manufacturer_id) on delete cascade
);

-- Recall Hazards
create table Recall_Hazards (
    hazard_id INT AUTO_INCREMENT PRIMARY KEY,
    recall_id INT NOT NULL,
    hazard_description TEXT NOT NULL,
    FOREIGN KEY (recall_id) references Recalls(recall_id) on delete cascade
);

-- Recall Remedies
create table Recall_Remedies (
    remedy_id INT AUTO_INCREMENT PRIMARY KEY,
    recall_id INT NOT NULL,
    remedy_description TEXT NOT NULL,
    FOREIGN KEY (recall_id) references Recalls(recall_id) on delete cascade
);

-- Recall UPCs
create table Recall_UPCs (
    recall_id INT NOT NULL,
    upc VARCHAR(32) NOT NULL,
    PRIMARY KEY (recall_id, upc),
    FOREIGN KEY (recall_id) references Recalls(recall_id) on delete cascade
);

-- Recall Matches
create table Recall_Matches (
    match_id INT AUTO_INCREMENT PRIMARY KEY,
    user_product_id INT NOT NULL,
    recall_id INT NOT NULL,
    match_reason TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NEW'
    CHECK (status IN ('NEW', 'VIEWED', 'DISMISSED')),
    matched_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_product_id, recall_id),
    FOREIGN KEY (user_product_id) references User_Products(user_product_id) on delete cascade,
    FOREIGN KEY (recall_id) references Recalls(recall_id) on delete cascade
);

-- ============================================================
-- Recall search performance indexes
-- ============================================================

-- Supports inclusive date-range filtering and chronological
-- retrieval of recall summaries.
CREATE INDEX idx_recalls_date
ON Recalls (recall_date);

-- Supports exact product-type filtering and retrieval of
-- associated recall IDs through a covering index.
CREATE INDEX idx_recall_products_type_recall
ON Recall_Products (product_type, recall_id);

-- ============================================================
-- Recall matching performance index
-- ============================================================

-- Supports exact UPC lookups during recall checks. The primary
-- key of Recall_UPCs starts with recall_id, so it cannot be used
-- to find recalls by UPC alone.
CREATE INDEX idx_recall_upcs_upc
ON Recall_UPCs (upc);
