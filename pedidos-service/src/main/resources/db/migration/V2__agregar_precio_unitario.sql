-- Desde la fase 2 cada ítem guarda el precio que tenía el producto al momento del pedido.
-- Los pedidos de la fase 1 no tenían precio y solo existieron en entornos locales de
-- desarrollo, así que se descartan en lugar de inventarles uno.
DELETE FROM pedidos;

ALTER TABLE items_pedido
    ADD COLUMN precio_unitario NUMERIC(12, 2) NOT NULL CHECK (precio_unitario > 0);
