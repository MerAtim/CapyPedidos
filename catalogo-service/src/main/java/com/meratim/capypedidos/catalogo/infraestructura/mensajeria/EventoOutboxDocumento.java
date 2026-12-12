package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import java.time.Instant;
import java.util.UUID;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Un evento esperando ser publicado en Kafka. El {@code ObjectId} crece con el tiempo, así
 * que ordenar por él respeta el orden en que ocurrieron. {@code contextoTraza} guarda la traza
 * que generó el evento, para continuarla al publicarlo.
 */
@Document("outbox")
record EventoOutboxDocumento(@Id ObjectId id, String eventoId, String topico, String clave, String tipo,
        String payload, Instant creadoEn, Instant publicadoEn, String contextoTraza) {

    static EventoOutboxDocumento nuevo(String topico, String clave, String tipo, String payload, Instant cuando,
            String contextoTraza) {
        return new EventoOutboxDocumento(null, UUID.randomUUID().toString(), topico, clave, tipo, payload, cuando,
                null, contextoTraza);
    }

    EventoOutboxDocumento publicado(Instant cuando) {
        return new EventoOutboxDocumento(id, eventoId, topico, clave, tipo, payload, creadoEn, cuando, contextoTraza);
    }
}
