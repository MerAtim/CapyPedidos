package com.meratim.capypedidos.pedidos.infraestructura.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publica en Kafka los eventos pendientes del outbox, en orden.
 *
 * <p>Garantiza entrega <em>al menos una vez</em>: si el servicio se cae después de publicar y
 * antes de marcar la fila, el evento sale de nuevo. Por eso quien lo consume tiene que ser
 * idempotente.
 */
@Component
class RelayOutbox {

    private static final Logger log = LoggerFactory.getLogger(RelayOutbox.class);
    private static final int LOTE = 100;

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final Clock reloj;

    RelayOutbox(OutboxRepository outbox, KafkaTemplate<String, String> kafka, Clock reloj) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.reloj = reloj;
    }

    @Scheduled(fixedDelayString = "${capypedidos.outbox.intervalo-ms:500}")
    @Transactional
    public void publicarPendientes() {
        for (var evento : outbox.tomarPendientes(LOTE)) {
            try {
                var registro = new ProducerRecord<>(evento.topico(), evento.clave(), evento.payload());
                registro.headers().add("tipo", evento.tipo().getBytes(StandardCharsets.UTF_8));
                registro.headers().add("evento-id", evento.eventoId().toString().getBytes(StandardCharsets.UTF_8));
                kafka.send(registro).get(10, TimeUnit.SECONDS);
                evento.marcarPublicado(reloj.instant());
            } catch (Exception e) {
                // Se corta el lote para no desordenar: lo que quedó sin marcar sale en la próxima vuelta.
                log.warn("No se pudo publicar el evento {} ({}); se reintenta en la próxima vuelta",
                        evento.eventoId(), evento.tipo(), e);
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                return;
            }
        }
    }
}
