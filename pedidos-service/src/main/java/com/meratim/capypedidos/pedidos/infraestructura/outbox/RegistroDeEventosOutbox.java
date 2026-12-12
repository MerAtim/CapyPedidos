package com.meratim.capypedidos.pedidos.infraestructura.outbox;

import com.meratim.capypedidos.pedidos.aplicacion.RegistroDeEventos;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.EventoDePedido;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Adaptador: en vez de publicar en Kafka, guarda el evento en la tabla outbox. */
@Component
class RegistroDeEventosOutbox implements RegistroDeEventos {

    private final OutboxRepository outbox;
    private final ObjectMapper json;
    private final Clock reloj;
    private final ContextoDeTraza traza;
    private final String topico;

    RegistroDeEventosOutbox(OutboxRepository outbox, ObjectMapper json, Clock reloj, ContextoDeTraza traza,
            @Value("${capypedidos.topicos.pedidos}") String topico) {
        this.outbox = outbox;
        this.json = json;
        this.reloj = reloj;
        this.traza = traza;
        this.topico = topico;
    }

    /** Exige una transacción en curso: un evento guardado fuera de la del pedido no sirve de nada. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(EventoDePedido evento) {
        outbox.save(new EventoOutbox(topico, evento.pedidoId().toString(), evento.tipo(),
                json.writeValueAsString(evento), reloj.instant(), traza.capturar()));
    }
}
