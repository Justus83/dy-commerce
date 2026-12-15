CREATE TABLE platform_access_audit (
    id CHAR(36) NOT NULL PRIMARY KEY,
    actor_user_id CHAR(36) NOT NULL,
    action VARCHAR(100) NOT NULL,
    target_business_id CHAR(36) NULL,
    accessed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_platform_audit_actor_time (actor_user_id, accessed_at),
    CONSTRAINT fk_platform_audit_actor FOREIGN KEY (actor_user_id) REFERENCES app_users(id),
    CONSTRAINT fk_platform_audit_business FOREIGN KEY (target_business_id) REFERENCES businesses(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
