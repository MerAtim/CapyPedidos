package com.meratim.capypedidos.notificaciones.infraestructura;

import com.meratim.capypedidos.notificaciones.aplicacion.Notificacion;
import com.meratim.capypedidos.notificaciones.aplicacion.Notificador;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Simula el envío escribiéndolo en el log. Para mandar mails de verdad alcanza con otro
 * adaptador de {@link Notificador}; el resto del servicio no cambia.
 */
@Component
class NotificadorPorLog implements Notificador {

    private static final Logger log = LoggerFactory.getLogger(NotificadorPorLog.class);

    @Override
    public void enviar(Notificacion notificacion) {
        log.info("[mail simulado] Pedido {} | {} | {}", notificacion.pedidoId(), notificacion.asunto(),
                notificacion.cuerpo());
    }
}
