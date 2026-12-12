package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import com.meratim.capypedidos.pedidos.aplicacion.PedidoService;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Escucha la respuesta del catálogo y cierra el pedido: confirmado o rechazado. */
@Component
class ConsumidorDeEventosDeCatalogo {

    private static final Logger log = LoggerFactory.getLogger(ConsumidorDeEventosDeCatalogo.class);

    private final PedidoService pedidos;
    private final ObjectMapper json;

    ConsumidorDeEventosDeCatalogo(PedidoService pedidos, ObjectMapper json) {
        this.pedidos = pedidos;
        this.json = json;
    }

    @KafkaListener(topics = "${capypedidos.topicos.catalogo}")
    void recibir(ConsumerRecord<String, String> registro) {
        var tipo = registro.headers().lastHeader("tipo");
        var nombre = tipo == null ? "" : new String(tipo.value(), StandardCharsets.UTF_8);

        switch (nombre) {
            case "StockReservado" -> pedidos.confirmar(leer(registro).pedidoId());
            case "StockRechazado" -> {
                var evento = leer(registro);
                pedidos.rechazar(evento.pedidoId(), evento.motivo());
            }
            default -> log.debug("Se ignora el evento {} del pedido {}", nombre, registro.key());
        }
    }

    private EventoDeStockMensaje leer(ConsumerRecord<String, String> registro) {
        return json.readValue(registro.value(), EventoDeStockMensaje.class);
    }
}
