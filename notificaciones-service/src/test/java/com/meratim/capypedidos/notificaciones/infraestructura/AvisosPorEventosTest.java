package com.meratim.capypedidos.notificaciones.infraestructura;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;

import com.meratim.capypedidos.notificaciones.TestcontainersConfiguration;
import com.meratim.capypedidos.notificaciones.aplicacion.Notificador;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** De punta a punta: los eventos de pedidos llegan por Kafka y salen como avisos. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AvisosPorEventosTest {

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Value("${capypedidos.topicos.pedidos}")
    String topico;

    @MockitoBean
    Notificador notificador;

    @Test
    void avisaUnaSolaVezAunqueElEventoLlegueRepetido() throws Exception {
        var pedido = UUID.randomUUID();
        var eventoId = UUID.randomUUID().toString();
        var json = """
                {"pedidoId": "%s", "total": 9001.00, "ocurridoEn": "2026-12-12T15:00:00Z"}""".formatted(pedido);

        publicar(pedido, "PedidoConfirmado", eventoId, json);
        publicar(pedido, "PedidoConfirmado", eventoId, json);

        then(notificador).should(timeout(20_000))
                .enviar(argThat(n -> n.pedidoId().equals(pedido) && n.cuerpo().contains("$9.001,00")));
        then(notificador).should(after(2_000).times(1)).enviar(argThat(n -> n.pedidoId().equals(pedido)));
    }

    @Test
    void noAvisaDeLosEventosQueNoLeTocan() throws Exception {
        var pedido = UUID.randomUUID();

        publicar(pedido, "PedidoCreado", UUID.randomUUID().toString(), """
                {"pedidoId": "%s", "items": []}""".formatted(pedido));

        then(notificador).should(after(3_000).never()).enviar(argThat(n -> n.pedidoId().equals(pedido)));
    }

    private void publicar(UUID pedido, String tipo, String eventoId, String json) throws Exception {
        var registro = new ProducerRecord<>(topico, pedido.toString(), json);
        registro.headers().add("tipo", tipo.getBytes(StandardCharsets.UTF_8));
        registro.headers().add("evento-id", eventoId.getBytes(StandardCharsets.UTF_8));
        kafka.send(registro).get();
    }
}
