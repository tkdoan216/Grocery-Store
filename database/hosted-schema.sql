CREATE TABLE IF NOT EXISTS accounts (
    user_id       INT          NOT NULL AUTO_INCREMENT,
    name          VARCHAR(100) NOT NULL,
    username      VARCHAR(50)  NOT NULL,
    phone_number  VARCHAR(20)  NOT NULL,
    password      VARCHAR(255) NOT NULL,          -- stores a password HASH, never plain text
    role          ENUM('CUSTOMER', 'MANAGER', 'DELIVERYMAN', 'ADMIN') NOT NULL,
    address       VARCHAR(255) NULL,              -- Customer only
    staff_id      VARCHAR(20)  NULL,              -- Staff only (Manager, Deliveryman, Admin)
    active        BOOLEAN      NOT NULL DEFAULT TRUE,  -- Staff.isWorking()
    PRIMARY KEY (user_id),
    UNIQUE KEY uq_users_username (username),
    UNIQUE KEY uq_users_phone (phone_number),
    UNIQUE KEY uq_users_staff_id (staff_id),
    CONSTRAINT chk_users_role_fields CHECK (
        (role = 'CUSTOMER' AND address IS NOT NULL AND staff_id IS NULL)
        OR (role <> 'CUSTOMER' AND staff_id IS NOT NULL)
    )
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS categories (
    category_id    INT          NOT NULL AUTO_INCREMENT,
    category_name  VARCHAR(100) NOT NULL,
    description    VARCHAR(255) NULL,
    PRIMARY KEY (category_id),
    UNIQUE KEY uq_categories_name (category_name)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS products (
    product_id       INT           NOT NULL AUTO_INCREMENT,
    product_name     VARCHAR(150)  NOT NULL,
    price            DECIMAL(10,2) NOT NULL,
    expiration_date  DATE          NULL,
    category_id      INT           NOT NULL,
    active           BOOLEAN       NOT NULL DEFAULT TRUE,
    low_stock_threshold INT        NOT NULL DEFAULT 10,
    PRIMARY KEY (product_id),
    CONSTRAINT chk_products_low_stock CHECK (low_stock_threshold >= 0),
    KEY idx_products_name (product_name),
    KEY idx_products_expiration (expiration_date),
    CONSTRAINT chk_products_price CHECK (price >= 0),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id)
        REFERENCES categories (category_id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS inventory_batches (
    batch_id             INT  NOT NULL AUTO_INCREMENT,
    product_id           INT  NOT NULL,
    quantity             INT  NOT NULL DEFAULT 0,
    low_stock_threshold  INT  NOT NULL DEFAULT 10,
    restock_date         DATE NULL,
    expiration_date      DATE NULL,
    received_quantity    INT NULL,
    discarded_at         DATETIME NULL,
    PRIMARY KEY (batch_id),
    KEY idx_batches_product_expiry (product_id, discarded_at, expiration_date, batch_id),
    CONSTRAINT chk_batches_received CHECK (received_quantity IS NULL OR received_quantity >= quantity),
    CONSTRAINT chk_batches_quantity  CHECK (quantity >= 0),
    CONSTRAINT chk_batches_threshold CHECK (low_stock_threshold >= 0),
    CONSTRAINT fk_batches_product FOREIGN KEY (product_id)
        REFERENCES products (product_id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS orders (
    order_id          INT           NOT NULL AUTO_INCREMENT,
    customer_id       INT           NOT NULL,
    order_date        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status            ENUM('PENDING', 'BEING_DELIVERED', 'DELIVERED')
                                    NOT NULL DEFAULT 'PENDING',
    total_amount      DECIMAL(12,2) NOT NULL,
    delivery_address  VARCHAR(255)  NOT NULL,
    deliveryman_id    INT           NULL,
    PRIMARY KEY (order_id),
    KEY idx_orders_status (status),
    KEY idx_orders_date (order_date),
    CONSTRAINT chk_orders_total CHECK (total_amount >= 0),
    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id)
        REFERENCES accounts (user_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_orders_deliveryman FOREIGN KEY (deliveryman_id)
        REFERENCES accounts (user_id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS order_items (
    order_id    INT           NOT NULL,
    product_id  INT           NOT NULL,
    quantity    INT           NOT NULL,
    unit_price  DECIMAL(10,2) NOT NULL,
    PRIMARY KEY (order_id, product_id),
    CONSTRAINT chk_items_quantity CHECK (quantity > 0),
    CONSTRAINT chk_items_price    CHECK (unit_price >= 0),
    CONSTRAINT fk_items_order FOREIGN KEY (order_id)
        REFERENCES orders (order_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_items_product FOREIGN KEY (product_id)
        REFERENCES products (product_id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB;
