CREATE TABLE business_staff_invitations (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    invite_email VARCHAR(254) NOT NULL,
    role VARCHAR(32) NOT NULL,
    branch_ids_text VARCHAR(1200) NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    invited_by CHAR(36) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    accepted_at TIMESTAMP(6) NULL,
    revoked_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_business_invite_pending (business_id,invite_email,expires_at),
    CONSTRAINT chk_business_invitation_role CHECK (role IN ('MANAGER','CASHIER')),
    CONSTRAINT fk_business_invitation_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_invitation_actor FOREIGN KEY (invited_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
