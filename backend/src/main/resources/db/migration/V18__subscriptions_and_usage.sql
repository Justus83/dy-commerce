CREATE TABLE subscription_plans (
    id CHAR(36) NOT NULL PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    monthly_price DECIMAL(15,2) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'KES',
    max_users INT NULL,
    max_branches INT NULL,
    monthly_ai_tokens BIGINT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_subscription_plan_price CHECK (monthly_price >= 0),
    CONSTRAINT chk_subscription_plan_limits CHECK ((max_users IS NULL OR max_users > 0) AND (max_branches IS NULL OR max_branches > 0) AND (monthly_ai_tokens IS NULL OR monthly_ai_tokens >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_subscriptions (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL UNIQUE,
    plan_id CHAR(36) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'TRIALING',
    current_period_start TIMESTAMP(6) NOT NULL,
    current_period_end TIMESTAMP(6) NOT NULL,
    cancel_at_period_end BOOLEAN NOT NULL DEFAULT FALSE,
    provider VARCHAR(40) NULL,
    provider_subscription_id VARCHAR(160) NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_business_subscription_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_subscription_plan FOREIGN KEY (plan_id) REFERENCES subscription_plans(id),
    CONSTRAINT chk_business_subscription_status CHECK (status IN ('TRIALING','ACTIVE','PAST_DUE','CANCELLED','EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE subscription_invoices (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    subscription_id CHAR(36) NOT NULL,
    invoice_number VARCHAR(50) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    currency CHAR(3) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DUE',
    due_at TIMESTAMP(6) NOT NULL,
    paid_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_subscription_invoice_number (invoice_number),
    CONSTRAINT fk_subscription_invoice_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_subscription_invoice_subscription FOREIGN KEY (subscription_id) REFERENCES business_subscriptions(id) ON DELETE CASCADE,
    CONSTRAINT chk_subscription_invoice_amount CHECK (amount >= 0),
    CONSTRAINT chk_subscription_invoice_status CHECK (status IN ('DUE','PAID','FAILED','VOID'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_usage_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    usage_type VARCHAR(40) NOT NULL,
    quantity BIGINT NOT NULL,
    reference_id VARCHAR(160) NULL,
    recorded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_usage_business_type_time (business_id, usage_type, recorded_at),
    CONSTRAINT fk_usage_event_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT chk_usage_event_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
