package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Publica en Kafka los eventos pendientes del outbox, en orden.
 *
 * <p>Entrega <em>al menos una vez</em>: si el servicio se cae entre publicar y marcar, el
 * evento sale de nuevo. Con varias instancias del catálogo también podría salir repetido,
 * porque MongoDB no tiene {@code SKIP LOCKED}; los consumidores lo toleran porque son
 * idempotentes.
 */
@Component
class RelayOutbox {

    private static final Logger log = LoggerFactory.getLogger(RelayOutbox.class);
    private static final Limit LOTE = Limit.of(100);

    private final OutboxMongoRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final Clock reloj;

    RelayOutbox(OutboxMongoRepository outbox, KafkaTemplate<String, String> kafka, Clock reloj) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.reloj = reloj;
    }

    @Scheduled(fixedDelayString = "${capypedidos.outbox.intervalo-ms:500}")
    public void publicarPendientes() {
        for (var evento : outbox.findByPublicadoEnIsNullOrderByIdAsc(LOTE)) {
            try {
                var registro = new ProducerRecord<>(evento.topico(), evento.clave(), evento.payload());
                registro.headers().add("tipo", evento.tipo().getBytes(StandardCharsets.UTF_8));
                registro.headers().add("evento-id", evento.eventoId().getBytes(StandardCharsets.UTF_8));
                kafka.send(registro).get(10, TimeUnit.SECONDS);
                outbox.save(evento.publicado(reloj.instant()));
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
