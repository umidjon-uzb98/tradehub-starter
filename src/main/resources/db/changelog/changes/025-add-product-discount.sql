--liquibase formatted sql

--changeset umidjon:025-add-product-discount
ALTER TABLE products
    ADD COLUMN discount DECIMAL(5,2) DEFAULT 0;

--rollback ALTER TABLE products DROP COLUMN discount;