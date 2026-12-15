ALTER TABLE business_websites
    ADD COLUMN font_family VARCHAR(80) NOT NULL DEFAULT 'system-ui',
    ADD COLUMN navigation_json JSON NOT NULL DEFAULT (JSON_ARRAY()),
    ADD COLUMN custom_domain VARCHAR(253) NULL,
    ADD COLUMN domain_verification_token CHAR(64) NULL,
    ADD COLUMN custom_domain_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD UNIQUE KEY uq_business_website_custom_domain (custom_domain);

CREATE TABLE website_contact_submissions (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    page_slug VARCHAR(100) NOT NULL,
    customer_name VARCHAR(120) NOT NULL,
    customer_email VARCHAR(254) NOT NULL,
    message TEXT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'NEW',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_website_contact_business_time (business_id, created_at),
    CONSTRAINT fk_website_contact_business FOREIGN KEY (business_id)
        REFERENCES businesses(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
