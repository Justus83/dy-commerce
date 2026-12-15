CREATE TABLE agent_commerce_threads (
    id CHAR(36) NOT NULL PRIMARY KEY,
    customer_user_id CHAR(36) NOT NULL,
    customer_billing_business_id CHAR(36) NOT NULL,
    seller_business_id CHAR(36) NOT NULL,
    seller_branch_id CHAR(36) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PROPOSED',
    request_text VARCHAR(400) NOT NULL,
    approval_token_hash CHAR(64) NOT NULL,
    order_id CHAR(36) NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    approved_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_agent_commerce_approval_token (approval_token_hash),
    INDEX ix_agent_commerce_customer (customer_user_id, created_at),
    INDEX ix_agent_commerce_seller (seller_business_id, status, created_at),
    CONSTRAINT fk_agent_commerce_customer FOREIGN KEY (customer_user_id) REFERENCES app_users(id) ON DELETE CASCADE,
    CONSTRAINT fk_agent_commerce_billing_business FOREIGN KEY (customer_billing_business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_agent_commerce_seller_business FOREIGN KEY (seller_business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_agent_commerce_seller_branch FOREIGN KEY (seller_branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_agent_commerce_order FOREIGN KEY (order_id) REFERENCES customer_orders(id),
    CONSTRAINT chk_agent_commerce_status CHECK (status IN ('PROPOSED','APPROVED','DECLINED','EXPIRED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE agent_commerce_messages (
    id CHAR(36) NOT NULL PRIMARY KEY,
    thread_id CHAR(36) NOT NULL,
    role VARCHAR(20) NOT NULL,
    body VARCHAR(4000) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_agent_commerce_messages (thread_id, created_at),
    CONSTRAINT fk_agent_commerce_message_thread FOREIGN KEY (thread_id) REFERENCES agent_commerce_threads(id) ON DELETE CASCADE,
    CONSTRAINT chk_agent_commerce_message_role CHECK (role IN ('CUSTOMER_AGENT','BUSINESS_AGENT','SYSTEM'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE agent_commerce_proposals (
    id CHAR(36) NOT NULL PRIMARY KEY,
    thread_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    line_total DECIMAL(15,2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_agent_commerce_proposal_thread (thread_id, status),
    CONSTRAINT fk_agent_commerce_proposal_thread FOREIGN KEY (thread_id) REFERENCES agent_commerce_threads(id) ON DELETE CASCADE,
    CONSTRAINT fk_agent_commerce_proposal_variant FOREIGN KEY (variant_id) REFERENCES inventory_variants(id),
    CONSTRAINT chk_agent_commerce_proposal_quantity CHECK (quantity > 0),
    CONSTRAINT chk_agent_commerce_proposal_totals CHECK (unit_price >= 0 AND line_total >= 0),
    CONSTRAINT chk_agent_commerce_proposal_status CHECK (status IN ('PENDING','APPROVED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
