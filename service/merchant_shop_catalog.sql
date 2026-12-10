-- Run after merchant_workspaces.sql in the selected shopping database.
CREATE TABLE IF NOT EXISTS shop_storefront (
    shop_id BIGINT UNSIGNED PRIMARY KEY,
    home_title VARCHAR(80) NOT NULL DEFAULT '',
    home_notice VARCHAR(300) NOT NULL DEFAULT '',
    home_mode VARCHAR(6) NOT NULL DEFAULT 'auto',
    member_enabled TINYINT(1) NOT NULL DEFAULT 0,
    member_title VARCHAR(80) NOT NULL DEFAULT '',
    member_threshold VARCHAR(500) NOT NULL DEFAULT '',
    member_benefits VARCHAR(1000) NOT NULL DEFAULT '',
    member_notes VARCHAR(500) NOT NULL DEFAULT '',
    CONSTRAINT fk_storefront_shop FOREIGN KEY (shop_id) REFERENCES shop(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS shop_category (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    shop_id BIGINT UNSIGNED NOT NULL,
    name VARCHAR(60) NOT NULL,
    sort_order INT NOT NULL DEFAULT 100,
    UNIQUE KEY uk_shop_category_name (shop_id, name),
    UNIQUE KEY uk_shop_category_owner (shop_id, id),
    CONSTRAINT fk_shop_category_shop FOREIGN KEY (shop_id) REFERENCES shop(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS shop_product_display (
    product_id BIGINT UNSIGNED PRIMARY KEY,
    shop_id BIGINT UNSIGNED NOT NULL,
    shop_category_id BIGINT UNSIGNED NULL,
    sort_order INT NOT NULL DEFAULT 100,
    home_featured TINYINT(1) NOT NULL DEFAULT 0,
    CONSTRAINT fk_shop_display_product FOREIGN KEY (product_id) REFERENCES product(id),
    CONSTRAINT fk_shop_display_shop FOREIGN KEY (shop_id) REFERENCES shop(id),
    CONSTRAINT fk_shop_display_category FOREIGN KEY (shop_id, shop_category_id) REFERENCES shop_category(shop_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
