-- Quién hizo cada pedido: el id del usuario en Keycloak (el "sub" de su token).
-- Los pedidos anteriores a la autenticación no tienen dueño: quedan a nombre de 'sin-cliente',
-- y solo un administrador los puede ver.
ALTER TABLE pedidos ADD COLUMN cliente_id VARCHAR(100) NOT NULL DEFAULT 'sin-cliente';
ALTER TABLE pedidos ALTER COLUMN cliente_id DROP DEFAULT;

-- Cada cliente lista sus pedidos.
CREATE INDEX idx_pedidos_cliente ON pedidos (cliente_id, creado_en DESC);
