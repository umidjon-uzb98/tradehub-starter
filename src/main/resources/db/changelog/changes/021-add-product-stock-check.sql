--liquibase formatted sql

--changeset umidjon:021-add-product-stock-check
ALTER TABLE products
    ADD CONSTRAINT chk_products_stock CHECK (stock >= 0);