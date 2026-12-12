-- La traza del request que generó cada evento: el relay la continúa al publicarlo en Kafka.
ALTER TABLE outbox ADD COLUMN contexto_traza VARCHAR(1000);
