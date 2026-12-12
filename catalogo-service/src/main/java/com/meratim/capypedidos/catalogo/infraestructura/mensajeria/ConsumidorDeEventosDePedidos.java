package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import com.meratim.capypedidos.catalogo.aplicacion.ReservaDeStockService;
import com.meratim.capypedidos.catalogo.dominio.Reserva;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Escucha los eventos de pedidos y dispara el paso del catálogo en la saga. */
@Component
class ConsumidorDeEventosDePedidos {

    private static final Logger log = LoggerFactory.getLogger(ConsumidorDeEventosDePedidos.class);

    private final ReservaDeStockService reservas;
    private final ObjectMapper json;

    ConsumidorDeEventosDePedidos(ReservaDeStockService reservas, ObjectMapper json) {
        this.reservas = reservas;
        this.json = json;
    }

    @KafkaListener(topics = "${capypedidos.topicos.pedidos}")
    void recibir(ConsumerRecord<String, String> registro) {
        var tipo = registro.headers().lastHeader("tipo");
        var nombre = tipo == null ? "" : new String(tipo.value(), StandardCharsets.UTF_8);

        switch (nombre) {
            case "PedidoCreado" -> {
                var evento = json.readValue(registro.value(), PedidoCreadoMensaje.class);
                reservas.reservar(evento.pedidoId(), evento.items().stream()
                        .map(i -> new Reserva.Linea(i.productoId(), i.cantidad())).toList());
            }
            case "PedidoCancelado" ->
                reservas.devolver(json.readValue(registro.value(), PedidoCanceladoMensaje.class).pedidoId());
            // El tópico trae más eventos de pedidos; el catálogo solo reacciona a los que le importan.
            default -> log.debug("Se ignora el evento {} del pedido {}", nombre, registro.key());
        }
    }
}
