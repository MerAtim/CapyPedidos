package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import java.time.Instant;
import java.util.UUID;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Un evento esperando ser publicado en Kafka. El {@code ObjectId} crece con el tiempo, así
 * que ordenar por él respeta el orden en que ocurrieron.
 */
@Document("outbox")
record EventoOutboxDocumento(@Id ObjectId id, String eventoId, String topico, String clave, String tipo,
        String payload, Instant creadoEn, Instant publicadoEn) {

    static EventoOutboxDocumento nuevo(String topico, String clave, String tipo, String payload, Instant cuando) {
        return new EventoOutboxDocumento(null, UUID.randomUUID().toString(), topico, clave, tipo, payload, cuando,
                null);
    }

    EventoOutboxDocumento publicado(Instant cuando) {
        return new EventoOutboxDocumento(id, eventoId, topico, clave, tipo, payload, creadoEn, cuando);
    }
}
