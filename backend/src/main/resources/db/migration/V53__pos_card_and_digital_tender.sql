ALTER TABLE sales
    DROP CHECK chk_sales_payment_method,
    ADD CONSTRAINT chk_sales_payment_method
        CHECK (payment_method IN ('CASH','CARD','DIGITAL','ORDER'));
