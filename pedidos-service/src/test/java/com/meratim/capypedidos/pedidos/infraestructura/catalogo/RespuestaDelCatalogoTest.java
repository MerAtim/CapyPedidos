package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;

import com.jayway.jsonpath.JsonPath;
import com.meratim.capypedidos.pedidos.TestcontainersConfiguration;
import com.meratim.capypedidos.pedidos.aplicacion.Catalogo;
import com.meratim.capypedidos.pedidos.aplicacion.LineaSolicitada;
import com.meratim.capypedidos.pedidos.aplicacion.PedidoService;
import com.meratim.capypedidos.pedidos.aplicacion.Solicitante;
import com.meratim.capypedidos.pedidos.aplicacion.ProductoCatalogo;
import com.meratim.capypedidos.pedidos.dominio.EstadoPedido;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** De punta a punta: la respuesta del catálogo llega por Kafka y cierra el pedido. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class RespuestaDelCatalogoTest {

    @Autowired
    PedidoService pedidos;

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumidores;

    @Value("${capypedidos.topicos.pedidos}")
    String topicoDePedidos;

    @Value("${capypedidos.topicos.catalogo}")
    String topicoDeCatalogo;

    @MockitoBean
    Catalogo catalogo;

    @BeforeEach
    void catalogoConStock() {
        given(catalogo.buscar(anyCollection()))
                .willReturn(List.of(new ProductoCatalogo("yerba", "Yerba", new BigDecimal("4500.50"), 10)));
    }

    @Test
    void conStockReservadoElPedidoSeConfirmaYSeAvisa() throws Exception {
        var pedido = pedidos.crear(Solicitante.cliente("id-de-clara"), List.of(new LineaSolicitada("yerba", 2))).id();

        responderDelCatalogo("StockReservado", pedido, """
                {"pedidoId": "%s", "ocurridoEn": "2026-12-12T15:00:00Z"}""".formatted(pedido));

        await().atMost(Duration.ofSeconds(20))
                .until(() -> pedidos.obtener(pedido).estado() == EstadoPedido.CONFIRMADO);
        var aviso = esperarEvento(pedido, "PedidoConfirmado");
        assertThat((Double) JsonPath.read(aviso.value(), "$.total")).isEqualTo(9001.00);
    }

    @Test
    void conStockRechazadoElPedidoSeRechazaConElMotivo() throws Exception {
        var pedido = pedidos.crear(Solicitante.cliente("id-de-clara"), List.of(new LineaSolicitada("yerba", 2))).id();

        responderDelCatalogo("StockRechazado", pedido, """
                {"pedidoId": "%s", "motivo": "Stock insuficiente de Yerba", "ocurridoEn": "2026-12-12T15:00:00Z"}"""
                .formatted(pedido));

        await().atMost(Duration.ofSeconds(20))
                .until(() -> pedidos.obtener(pedido).estado() == EstadoPedido.RECHAZADO);
        assertThat(pedidos.obtener(pedido).motivoRechazo()).isEqualTo("Stock insuficiente de Yerba");
        var aviso = esperarEvento(pedido, "PedidoRechazado");
        assertThat((String) JsonPath.read(aviso.value(), "$.motivo")).isEqualTo("Stock insuficiente de Yerba");
    }

    private void responderDelCatalogo(String tipo, UUID pedido, String json) throws Exception {
        var registro = new ProducerRecord<>(topicoDeCatalogo, pedido.toString(), json);
        registro.headers().add("tipo", tipo.getBytes(StandardCharsets.UTF_8));
        kafka.send(registro).get();
    }

    private ConsumerRecord<String, String> esperarEvento(UUID pedido, String tipo) {
        var propiedades = new Properties();
        propiedades.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (var consumidor = consumidores.createConsumer("test-" + UUID.randomUUID(), null, null, propiedades)) {
            consumidor.subscribe(List.of(topicoDePedidos));
            var vistos = new ArrayList<ConsumerRecord<String, String>>();
            await().atMost(Duration.ofSeconds(20)).until(() -> {
                consumidor.poll(Duration.ofMillis(500)).forEach(vistos::add);
                return vistos.stream().anyMatch(r -> es(r, pedido, tipo));
            });
            return vistos.stream().filter(r -> es(r, pedido, tipo)).findFirst().orElseThrow();
        }
    }

    private static boolean es(ConsumerRecord<String, String> registro, UUID pedido, String tipo) {
        var encabezado = registro.headers().lastHeader("tipo");
        return pedido.toString().equals(registro.key()) && encabezado != null
                && tipo.equals(new String(encabezado.value(), StandardCharsets.UTF_8));
    }
}
