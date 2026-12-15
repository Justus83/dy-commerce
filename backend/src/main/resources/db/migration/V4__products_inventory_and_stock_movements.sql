CREATE TABLE inventory_categories (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_inventory_category_name (business_id, name),
    CONSTRAINT fk_inventory_categories_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE inventory_brands (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_inventory_brand_name (business_id, name),
    CONSTRAINT fk_inventory_brands_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE inventory_suppliers (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    name VARCHAR(150) NOT NULL,
    email VARCHAR(254) NOT NULL DEFAULT '',
    phone VARCHAR(40) NOT NULL DEFAULT '',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_inventory_supplier_name (business_id, name),
    CONSTRAINT fk_inventory_suppliers_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE inventory_products (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    category_id CHAR(36) NULL,
    brand_id CHAR(36) NULL,
    name VARCHAR(180) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_inventory_products_business_id (business_id, id),
    INDEX ix_inventory_products_business_name (business_id, name),
    CONSTRAINT fk_inventory_products_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_inventory_products_category FOREIGN KEY (category_id) REFERENCES inventory_categories (id) ON DELETE SET NULL,
    CONSTRAINT fk_inventory_products_brand FOREIGN KEY (brand_id) REFERENCES inventory_brands (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE inventory_variants (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    product_id CHAR(36) NOT NULL,
    name VARCHAR(120) NOT NULL DEFAULT 'Standard',
    sku VARCHAR(80) NOT NULL,
    barcode VARCHAR(120) NULL,
    cost_price DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    selling_price DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    low_stock_level DECIMAL(15,3) NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_inventory_variants_business_id (business_id, id),
    UNIQUE KEY uq_inventory_variants_business_sku (business_id, sku),
    UNIQUE KEY uq_inventory_variants_business_barcode (business_id, barcode),
    INDEX ix_inventory_variants_product (business_id, product_id),
    CONSTRAINT fk_inventory_variants_product FOREIGN KEY (business_id, product_id)
        REFERENCES inventory_products (business_id, id) ON DELETE CASCADE,
    CONSTRAINT chk_inventory_variants_prices CHECK (cost_price >= 0 AND selling_price >= 0 AND low_stock_level >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE branch_stock (
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL DEFAULT 0,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (business_id, branch_id, variant_id),
    CONSTRAINT fk_branch_stock_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id) ON DELETE CASCADE,
    CONSTRAINT fk_branch_stock_variant FOREIGN KEY (business_id, variant_id)
        REFERENCES inventory_variants (business_id, id) ON DELETE CASCADE,
    CONSTRAINT chk_branch_stock_quantity CHECK (quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_movements (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    movement_type VARCHAR(20) NOT NULL,
    quantity_delta DECIMAL(15,3) NOT NULL,
    quantity_after DECIMAL(15,3) NOT NULL,
    reason VARCHAR(300) NOT NULL,
    supplier_id CHAR(36) NULL,
    created_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_stock_movements_business_date (business_id, created_at),
    INDEX ix_stock_movements_branch_variant (branch_id, variant_id, created_at),
    CONSTRAINT fk_stock_movements_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_stock_movements_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id) ON DELETE CASCADE,
    CONSTRAINT fk_stock_movements_variant FOREIGN KEY (business_id, variant_id)
        REFERENCES inventory_variants (business_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_stock_movements_supplier FOREIGN KEY (supplier_id) REFERENCES inventory_suppliers (id) ON DELETE SET NULL,
    CONSTRAINT fk_stock_movements_user FOREIGN KEY (created_by) REFERENCES app_users (id),
    CONSTRAINT chk_stock_movements_type CHECK (movement_type IN ('RECEIVE', 'ADJUSTMENT')),
    CONSTRAINT chk_stock_movements_quantities CHECK (quantity_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
