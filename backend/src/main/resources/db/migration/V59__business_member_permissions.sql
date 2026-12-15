CREATE TABLE business_member_permission_overrides (
    business_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    permission_code VARCHAR(40) NOT NULL,
    allowed BOOLEAN NOT NULL,
    updated_by CHAR(36) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (business_id,user_id,permission_code),
    CONSTRAINT fk_member_permission_membership FOREIGN KEY (business_id,user_id) REFERENCES business_memberships(business_id,user_id) ON DELETE CASCADE,
    CONSTRAINT fk_member_permission_updater FOREIGN KEY (updated_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
