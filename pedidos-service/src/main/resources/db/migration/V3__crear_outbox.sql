-- Patrón outbox: el evento se guarda en la misma transacción que el pedido y un proceso
-- aparte lo publica en Kafka. Así nunca queda un pedido sin su evento ni un evento sin pedido.
CREATE TABLE outbox (
    secuencia    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    evento_id    UUID                     NOT NULL UNIQUE,
    topico       VARCHAR(100)             NOT NULL,
    clave        VARCHAR(100)             NOT NULL,
    tipo         VARCHAR(100)             NOT NULL,
    payload      TEXT                     NOT NULL,
    creado_en    TIMESTAMP WITH TIME ZONE NOT NULL,
    publicado_en TIMESTAMP WITH TIME ZONE
);

-- El relay solo busca los pendientes: un índice parcial se mantiene chico aunque la tabla crezca.
CREATE INDEX idx_outbox_pendientes ON outbox (secuencia) WHERE publicado_en IS NULL;
