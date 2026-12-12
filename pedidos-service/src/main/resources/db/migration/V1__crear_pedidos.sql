CREATE TABLE pedidos (
    id         UUID PRIMARY KEY,
    estado     VARCHAR(20)              NOT NULL,
    creado_en  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE items_pedido (
    pedido_id   UUID        NOT NULL REFERENCES pedidos (id) ON DELETE CASCADE,
    producto_id VARCHAR(64) NOT NULL,
    cantidad    INTEGER     NOT NULL CHECK (cantidad > 0),
    PRIMARY KEY (pedido_id, producto_id)
);
