ALTER TABLE business_staff_invitations
    DROP CHECK chk_business_invitation_role,
    ADD CONSTRAINT chk_business_invitation_role
        CHECK (role IN ('ADMINISTRATOR','MANAGER','CASHIER','SALESPERSON'));
