-- Por qué el catálogo rechazó el pedido, para mostrárselo al cliente.
ALTER TABLE pedidos ADD COLUMN motivo_rechazo VARCHAR(1000);

-- Bloqueo optimista: si dos procesos cambian el mismo pedido a la vez, el segundo falla
-- en lugar de pisar al primero.
ALTER TABLE pedidos ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
