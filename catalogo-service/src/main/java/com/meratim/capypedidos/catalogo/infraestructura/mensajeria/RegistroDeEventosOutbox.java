package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import com.meratim.capypedidos.catalogo.aplicacion.RegistroDeEventos;
import com.meratim.capypedidos.catalogo.aplicacion.eventos.EventoDeCatalogo;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Adaptador: en vez de publicar en Kafka, guarda el evento en la colección outbox. */
@Component
class RegistroDeEventosOutbox implements RegistroDeEventos {

    private final OutboxMongoRepository outbox;
    private final ObjectMapper json;
    private final Clock reloj;
    private final ContextoDeTraza traza;
    private final String topico;

    RegistroDeEventosOutbox(OutboxMongoRepository outbox, ObjectMapper json, Clock reloj, ContextoDeTraza traza,
            @Value("${capypedidos.topicos.catalogo}") String topico) {
        this.outbox = outbox;
        this.json = json;
        this.reloj = reloj;
        this.traza = traza;
        this.topico = topico;
    }

    /** Exige una transacción en curso: un evento guardado fuera de la de la reserva no sirve de nada. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(EventoDeCatalogo evento) {
        outbox.insert(EventoOutboxDocumento.nuevo(topico, evento.pedidoId().toString(), evento.tipo(),
                json.writeValueAsString(evento), reloj.instant(), traza.capturar()));
    }
}
