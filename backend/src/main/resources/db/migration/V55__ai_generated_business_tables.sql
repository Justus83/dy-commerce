CREATE TABLE business_custom_tables (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    table_code VARCHAR(50) NOT NULL,
    table_name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    schema_json JSON NOT NULL,
    created_by CHAR(36) NOT NULL,
    updated_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_business_custom_table_code (business_id,table_code),
    UNIQUE KEY uq_business_custom_table_scope (business_id,id),
    CONSTRAINT fk_custom_table_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_custom_table_creator FOREIGN KEY (created_by) REFERENCES app_users(id),
    CONSTRAINT fk_custom_table_updater FOREIGN KEY (updated_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_custom_table_records (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    table_id CHAR(36) NOT NULL,
    record_json JSON NOT NULL,
    created_by CHAR(36) NOT NULL,
    updated_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    archived_at TIMESTAMP(6) NULL,
    INDEX ix_custom_table_records (business_id,table_id,archived_at,updated_at),
    CONSTRAINT fk_custom_record_table FOREIGN KEY (business_id,table_id) REFERENCES business_custom_tables(business_id,id) ON DELETE CASCADE,
    CONSTRAINT fk_custom_record_creator FOREIGN KEY (created_by) REFERENCES app_users(id),
    CONSTRAINT fk_custom_record_updater FOREIGN KEY (updated_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
