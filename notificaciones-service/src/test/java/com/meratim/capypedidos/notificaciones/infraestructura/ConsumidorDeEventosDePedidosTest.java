package com.meratim.capypedidos.notificaciones.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.meratim.capypedidos.notificaciones.aplicacion.AvisoDePedidosService;
import com.meratim.capypedidos.notificaciones.aplicacion.Notificacion;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** El consumidor sin Kafka ni Spring: qué hace con cada mensaje que le llega. */
class ConsumidorDeEventosDePedidosTest {

    private final List<Notificacion> enviadas = new ArrayList<>();
    private boolean fallarElProximoEnvio;
    private final ConsumidorDeEventosDePedidos consumidor = new ConsumidorDeEventosDePedidos(
            new AvisoDePedidosService(notificacion -> {
                if (fallarElProximoEnvio) {
                    fallarElProximoEnvio = false;
                    throw new IllegalStateException("el servidor de mail no responde");
                }
                enviadas.add(notificacion);
            }),
            new EventosYaProcesados(), JsonMapper.builder().build());

    @Test
    void avisaElRechazoConSuMotivo() {
        var pedido = UUID.randomUUID();

        consumidor.recibir(mensaje(pedido, "PedidoRechazado", "e1", """
                {"pedidoId": "%s", "motivo": "Sin stock de Yerba"}""".formatted(pedido)));

        assertThat(enviadas).singleElement()
                .satisfies(n -> assertThat(n.cuerpo()).contains("Sin stock de Yerba"));
    }

    @Test
    void avisaLaCancelacion() {
        var pedido = UUID.randomUUID();

        consumidor.recibir(mensaje(pedido, "PedidoCancelado", "e2", """
                {"pedidoId": "%s"}""".formatted(pedido)));

        assertThat(enviadas).singleElement()
                .satisfies(n -> assertThat(n.asunto()).isEqualTo("Cancelaste tu pedido"));
    }

    @Test
    void siElEnvioFallaElReintentoVuelveAAvisar() {
        var pedido = UUID.randomUUID();
        var registro = mensaje(pedido, "PedidoCancelado", "e3", """
                {"pedidoId": "%s"}""".formatted(pedido));
        fallarElProximoEnvio = true;

        assertThatThrownBy(() -> consumidor.recibir(registro)).isInstanceOf(IllegalStateException.class);
        consumidor.recibir(registro);

        assertThat(enviadas).hasSize(1);
    }

    @Test
    void sinIdDeEventoAvisaCadaVez() {
        var pedido = UUID.randomUUID();
        var json = """
                {"pedidoId": "%s"}""".formatted(pedido);

        consumidor.recibir(mensaje(pedido, "PedidoCancelado", null, json));
        consumidor.recibir(mensaje(pedido, "PedidoCancelado", null, json));

        assertThat(enviadas).hasSize(2);
    }

    private static ConsumerRecord<String, String> mensaje(UUID pedido, String tipo, String eventoId, String json) {
        var registro = new ConsumerRecord<>("pedidos.eventos", 0, 0L, pedido.toString(), json);
        registro.headers().add("tipo", tipo.getBytes(StandardCharsets.UTF_8));
        if (eventoId != null) {
            registro.headers().add("evento-id", eventoId.getBytes(StandardCharsets.UTF_8));
        }
        return registro;
    }
}
