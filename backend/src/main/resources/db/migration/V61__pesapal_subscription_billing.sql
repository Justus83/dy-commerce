CREATE TABLE pesapal_subscription_orders (
    id CHAR(36) NOT NULL PRIMARY KEY,
    merchant_reference VARCHAR(50) NOT NULL,
    tracking_id VARCHAR(80) NULL,
    business_id CHAR(36) NOT NULL,
    subscription_id CHAR(36) NOT NULL,
    invoice_id CHAR(36) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    currency CHAR(3) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    redirect_url VARCHAR(1000) NULL,
    provider_reference VARCHAR(120) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_pesapal_sub_merchant_reference (merchant_reference),
    UNIQUE KEY uq_pesapal_sub_tracking (tracking_id),
    CONSTRAINT fk_pesapal_sub_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_pesapal_sub_subscription FOREIGN KEY (subscription_id) REFERENCES business_subscriptions(id) ON DELETE CASCADE,
    CONSTRAINT fk_pesapal_sub_invoice FOREIGN KEY (invoice_id) REFERENCES subscription_invoices(id) ON DELETE CASCADE,
    CONSTRAINT chk_pesapal_sub_status CHECK (status IN ('PENDING','COMPLETED','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE pesapal_subscription_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    tracking_id VARCHAR(80) NOT NULL,
    merchant_reference VARCHAR(120) NOT NULL,
    status_code INT NOT NULL,
    amount DECIMAL(15,2) NULL,
    currency CHAR(3) NULL,
    confirmation_code VARCHAR(120) NULL,
    received_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_pesapal_subscription_event_tracking (tracking_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
