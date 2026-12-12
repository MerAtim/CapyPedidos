package com.meratim.capypedidos.notificaciones.infraestructura;

import com.meratim.capypedidos.notificaciones.aplicacion.AvisoDePedidosService;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Escucha cómo terminan los pedidos y avisa al cliente. */
@Component
class ConsumidorDeEventosDePedidos {

    private static final Logger log = LoggerFactory.getLogger(ConsumidorDeEventosDePedidos.class);

    private final AvisoDePedidosService avisos;
    private final EventosYaProcesados procesados;
    private final ObjectMapper json;

    ConsumidorDeEventosDePedidos(AvisoDePedidosService avisos, EventosYaProcesados procesados, ObjectMapper json) {
        this.avisos = avisos;
        this.procesados = procesados;
        this.json = json;
    }

    @KafkaListener(topics = "${capypedidos.topicos.pedidos}")
    void recibir(ConsumerRecord<String, String> registro) {
        var tipo = encabezado(registro, "tipo");
        if (!tipo.equals("PedidoConfirmado") && !tipo.equals("PedidoRechazado") && !tipo.equals("PedidoCancelado")) {
            return;
        }
        var eventoId = encabezado(registro, "evento-id");
        // Sin id no hay forma de reconocer un repetido: se avisa igual.
        if (!eventoId.isEmpty() && !procesados.marcar(eventoId)) {
            log.info("El evento {} ({}) ya se avisó; se ignora el repetido", eventoId, tipo);
            return;
        }
        try {
            var evento = json.readValue(registro.value(), EventoDePedidoMensaje.class);
            switch (tipo) {
                case "PedidoConfirmado" -> avisos.pedidoConfirmado(evento.pedidoId(), evento.total());
                case "PedidoRechazado" -> avisos.pedidoRechazado(evento.pedidoId(), evento.motivo());
                default -> avisos.pedidoCancelado(evento.pedidoId());
            }
        } catch (RuntimeException e) {
            procesados.olvidar(eventoId);
            throw e;
        }
    }

    private static String encabezado(ConsumerRecord<String, String> registro, String nombre) {
        var valor = registro.headers().lastHeader(nombre);
        return valor == null ? "" : new String(valor.value(), StandardCharsets.UTF_8);
    }
}
