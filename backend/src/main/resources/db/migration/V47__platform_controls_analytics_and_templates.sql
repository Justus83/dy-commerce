ALTER TABLE app_users
    ADD COLUMN account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN suspension_reason VARCHAR(250) NULL,
    ADD CONSTRAINT chk_app_user_account_status CHECK (account_status IN ('ACTIVE','SUSPENDED'));

ALTER TABLE businesses
    ADD COLUMN platform_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN platform_status_reason VARCHAR(250) NULL,
    ADD COLUMN archived_at TIMESTAMP(6) NULL,
    ADD CONSTRAINT chk_business_platform_status CHECK (platform_status IN ('ACTIVE','SUSPENDED','ARCHIVED'));

CREATE TABLE platform_settings (
    setting_key VARCHAR(80) NOT NULL PRIMARY KEY,
    setting_value JSON NOT NULL,
    updated_by CHAR(36) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_platform_setting_actor FOREIGN KEY (updated_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE platform_templates (
    id CHAR(36) NOT NULL PRIMARY KEY,
    template_type VARCHAR(20) NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    business_type VARCHAR(40) NOT NULL,
    configuration_json JSON NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by CHAR(36) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_platform_template_type_code (template_type,code),
    CONSTRAINT chk_platform_template_type CHECK (template_type IN ('WEBSITE','POS')),
    CONSTRAINT fk_platform_template_actor FOREIGN KEY (updated_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
