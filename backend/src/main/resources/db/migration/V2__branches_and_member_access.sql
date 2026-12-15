CREATE TABLE business_branches (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_business_branch_name (business_id, name),
    CONSTRAINT fk_business_branches_business FOREIGN KEY (business_id)
        REFERENCES businesses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_membership_branches (
    business_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    PRIMARY KEY (business_id, user_id, branch_id),
    CONSTRAINT fk_membership_branches_membership FOREIGN KEY (business_id, user_id)
        REFERENCES business_memberships (business_id, user_id) ON DELETE CASCADE,
    CONSTRAINT fk_membership_branches_branch FOREIGN KEY (branch_id)
        REFERENCES business_branches (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
