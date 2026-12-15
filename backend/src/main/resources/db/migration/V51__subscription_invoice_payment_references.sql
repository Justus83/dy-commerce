ALTER TABLE subscription_invoices
    ADD COLUMN payment_method VARCHAR(30) NULL,
    ADD COLUMN payment_reference VARCHAR(160) NULL,
    ADD UNIQUE KEY uq_subscription_invoice_payment_reference (payment_reference);
