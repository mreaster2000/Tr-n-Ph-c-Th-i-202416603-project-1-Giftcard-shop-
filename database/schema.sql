-- ============================================================================
-- Gift Card Shop — MySQL 8 Database Schema
-- ============================================================================
-- Matches the Spring Boot / Hibernate JPA entities in ../backend (1:1),
-- including gift card metadata (product.platform, product.region) and
-- automatic redemption code delivery (order_item.delivered_codes).
--
-- Note: SQL.mwb in this folder is the original conceptual ERD from Project 1.
-- This file is the executable MySQL schema used by the Spring Boot backend.
--
-- Usage:
--   mysql -u root -p < database/schema.sql
--
-- (You can also just run `CREATE DATABASE giftcard_shop;` and let Hibernate
-- create/update tables automatically via spring.jpa.hibernate.ddl-auto=update.)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS giftcard_shop
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE giftcard_shop;

-- ----------------------------------------------------------------------------
-- Users, addresses, and saved payment info
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS users (
    id          BIGINT       NOT NULL,
    email       VARCHAR(255) NOT NULL,
    first_name  VARCHAR(255),
    last_name   VARCHAR(255),
    mobile      VARCHAR(255),
    password    VARCHAR(255),
    role        VARCHAR(255),
    balance     BIGINT       DEFAULT 0,
    created_at  DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS users_seq (
    next_val BIGINT
) ENGINE=InnoDB;

INSERT INTO users_seq (next_val)
SELECT 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM users_seq);

CREATE TABLE IF NOT EXISTS address (
    id             BIGINT NOT NULL,
    user_id        BIGINT,
    first_name     VARCHAR(255),
    last_name      VARCHAR(255),
    street_address VARCHAR(255),
    city           VARCHAR(255),
    province       VARCHAR(255),
    zip_code       VARCHAR(255),
    mobile         VARCHAR(255),
    PRIMARY KEY (id),
    CONSTRAINT fk_address_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS address_seq (
    next_val BIGINT
) ENGINE=InnoDB;

INSERT INTO address_seq (next_val)
SELECT 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM address_seq);

CREATE TABLE IF NOT EXISTS payment_information (
    user_id         BIGINT NOT NULL,
    cardholder_name VARCHAR(255),
    cvv             VARCHAR(255),
    expiration_date DATE,
    CONSTRAINT fk_payment_info_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Catalog: categories, gift card products, denominations (sizes), and SKUs
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS category (
    id                 BIGINT      NOT NULL,
    name               VARCHAR(50) NOT NULL,
    level              INTEGER     NOT NULL,
    parent_category_id BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT fk_category_parent FOREIGN KEY (parent_category_id) REFERENCES category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS category_seq (
    next_val BIGINT
) ENGINE=InnoDB;

INSERT INTO category_seq (next_val)
SELECT 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM category_seq);

CREATE TABLE IF NOT EXISTS product (
    id                BIGINT        NOT NULL,
    version           BIGINT        NOT NULL DEFAULT 0,
    title             VARCHAR(255),
    description       VARCHAR(2000),
    brand             VARCHAR(255),
    platform          VARCHAR(60),
    region            VARCHAR(40),
    image_url         VARCHAR(255),
    price             INTEGER,
    discounted_price  INTEGER,
    discount_percent  DOUBLE,
    quantity          INTEGER,
    physical_quantity INTEGER,
    reserved_quantity INTEGER,
    num_ratings       INTEGER,
    category_id       BIGINT,
    created_at        DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_product_category_id (category_id),
    INDEX idx_product_discounted_price (discounted_price),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_seq (
    next_val BIGINT
) ENGINE=InnoDB;

INSERT INTO product_seq (next_val)
SELECT 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM product_seq);

CREATE TABLE IF NOT EXISTS product_sizes (
    product_id BIGINT NOT NULL,
    name       VARCHAR(255),
    quantity   INTEGER,
    CONSTRAINT uq_product_sizes UNIQUE (product_id, name, quantity),
    CONSTRAINT fk_product_sizes_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_sku (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    version          BIGINT       NOT NULL DEFAULT 0,
    spu_id           BIGINT,
    sku_code         VARCHAR(255) NOT NULL,
    tier_name        VARCHAR(255) NOT NULL,
    price            INTEGER      NOT NULL,
    discounted_price INTEGER      NOT NULL,
    quantity         INTEGER      NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT idx_sku_code UNIQUE (sku_code),
    CONSTRAINT fk_product_sku_product FOREIGN KEY (spu_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Shopping cart
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS cart (
    id                     BIGINT  NOT NULL AUTO_INCREMENT,
    user_id                BIGINT  NOT NULL,
    total_price            DOUBLE,
    total_item             DOUBLE,
    total_discounted_price INTEGER NOT NULL,
    discount               INTEGER NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_cart_user_id UNIQUE (user_id),
    CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS cart_item (
    id               BIGINT  NOT NULL AUTO_INCREMENT,
    cart_id          BIGINT,
    product_id       BIGINT,
    sku_id           BIGINT,
    user_id          BIGINT,
    size             VARCHAR(255),
    quantity         INTEGER NOT NULL,
    price            INTEGER,
    discounted_price INTEGER,
    PRIMARY KEY (id),
    INDEX idx_cart_item_cart_id (cart_id),
    INDEX idx_cart_item_user_id (user_id),
    CONSTRAINT fk_cart_item_cart FOREIGN KEY (cart_id) REFERENCES cart (id),
    CONSTRAINT fk_cart_item_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT fk_cart_item_sku FOREIGN KEY (sku_id) REFERENCES product_sku (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Orders & delivered gift card codes
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS orders (
    id                           BIGINT  NOT NULL,
    order_id                     VARCHAR(255),
    user_id                      BIGINT,
    shipping_address_id          BIGINT,
    order_date                   DATETIME(6),
    delivery_date                DATETIME(6),
    created_at                   DATETIME(6),
    order_status                 VARCHAR(255),
    total_price                  DOUBLE  NOT NULL,
    total_discounted_price       INTEGER,
    discount                     INTEGER,
    total_item                   INTEGER NOT NULL,
    recipient_name               VARCHAR(120),
    recipient_email              VARCHAR(160),
    recipient_phone              VARCHAR(40),
    gift_note                    VARCHAR(500),
    delivery_type                VARCHAR(30) DEFAULT 'INSTANT_DIGITAL',
    coupon_code                  VARCHAR(50),
    coupon_discount              INTEGER DEFAULT 0,
    payment_method               VARCHAR(255),
    status                       VARCHAR(255),
    payment_id                   VARCHAR(255),
    razorpay_payment_id          VARCHAR(255),
    razorpay_payment_link_id     VARCHAR(255),
    razorpay_payment_link_status VARCHAR(255),
    PRIMARY KEY (id),
    CONSTRAINT uq_orders_shipping_address UNIQUE (shipping_address_id),
    INDEX idx_orders_user_id (user_id),
    INDEX idx_orders_order_status (order_status),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_orders_address FOREIGN KEY (shipping_address_id) REFERENCES address (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS orders_seq (
    next_val BIGINT
) ENGINE=InnoDB;

INSERT INTO orders_seq (next_val)
SELECT 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM orders_seq);

CREATE TABLE IF NOT EXISTS order_item (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    order_id         BIGINT,
    product_id       BIGINT,
    user_id          BIGINT,
    size             VARCHAR(255),
    quantity         INTEGER       NOT NULL,
    price            INTEGER,
    discounted_price INTEGER,
    delivery_date    DATETIME(6),
    delivered_codes  VARCHAR(2000),
    PRIMARY KEY (id),
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_order_item_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Ratings and reviews
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS rating (
    id         BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    rating     DOUBLE,
    created_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_rating_user_product UNIQUE (user_id, product_id),
    CONSTRAINT fk_rating_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_rating_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS rating_seq (
    next_val BIGINT
) ENGINE=InnoDB;

INSERT INTO rating_seq (next_val)
SELECT 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM rating_seq);

CREATE TABLE IF NOT EXISTS review (
    id         BIGINT NOT NULL,
    user_id    BIGINT,
    product_id BIGINT,
    review     VARCHAR(255),
    created_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_review_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_review_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS review_seq (
    next_val BIGINT
) ENGINE=InnoDB;

INSERT INTO review_seq (next_val)
SELECT 1 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM review_seq);

-- ----------------------------------------------------------------------------
-- V2 Digital Storefront: Promo Coupons, Store Wallet Ledger, Persistent Wishlist
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS coupon (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    code             VARCHAR(50)  NOT NULL,
    description      VARCHAR(255),
    discount_type    VARCHAR(20)  NOT NULL DEFAULT 'PERCENT',
    discount_value   INTEGER      NOT NULL,
    min_order_amount INTEGER      NOT NULL DEFAULT 0,
    max_discount     INTEGER,
    usage_limit      INTEGER,
    used_count       INTEGER      NOT NULL DEFAULT 0,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    expires_at       DATETIME(6),
    created_at       DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_coupon_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS wallet_transaction (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL,
    tx_type       VARCHAR(20)  NOT NULL,
    amount        BIGINT       NOT NULL,
    balance_after BIGINT       NOT NULL,
    reference     VARCHAR(120),
    description   VARCHAR(255),
    created_at    DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_wallet_tx_user_id (user_id),
    CONSTRAINT fk_wallet_tx_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS wishlist_item (
    id         BIGINT NOT NULL AUTO_INCREMENT,
    user_id    BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    created_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_wishlist_user_product UNIQUE (user_id, product_id),
    CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_wishlist_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
