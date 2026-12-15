ALTER TABLE stock_movements DROP FOREIGN KEY fk_stock_movements_user;
ALTER TABLE stock_movements MODIFY created_by CHAR(36) NULL;
ALTER TABLE stock_movements ADD CONSTRAINT fk_stock_movements_user FOREIGN KEY (created_by) REFERENCES app_users(id);
ALTER TABLE stock_movements DROP CHECK chk_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIVE','ADJUSTMENT','SALE','RETURN','ONLINE_ORDER','ONLINE_CANCEL'));
