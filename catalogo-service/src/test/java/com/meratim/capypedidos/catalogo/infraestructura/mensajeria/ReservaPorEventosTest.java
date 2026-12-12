package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.is;

import com.jayway.jsonpath.JsonPath;
import com.meratim.capypedidos.catalogo.TestcontainersConfiguration;
import com.meratim.capypedidos.catalogo.dominio.Producto;
import com.meratim.capypedidos.catalogo.dominio.ProductoRepositorio;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * De punta a punta: un PedidoCreado entra por Kafka, se reserva en MongoDB y la respuesta sale por Kafka.
 *
 * <p>Las trazas quedan activas como en producción (sin export, Spring Boot no propaga el contexto),
 * pero no se envían a Zipkin.
 */
@SpringBootTest(properties = "management.tracing.export.zipkin.enabled=false")
@AutoConfigureTracing(export = true)
@Import(TestcontainersConfiguration.class)
class ReservaPorEventosTest {

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumidores;

    @Autowired
    ProductoRepositorio productos;

    @Value("${capypedidos.topicos.pedidos}")
    String topicoDePedidos;

    @Value("${capypedidos.topicos.catalogo}")
    String topicoDeCatalogo;

    @Test
    void reservaElStockYPublicaStockReservado() throws Exception {
        var yerba = productos.guardar(Producto.nuevo("Yerba", null, new BigDecimal("4500.00"), 10));
        var pedido = UUID.randomUUID().toString();

        publicarPedidoCreado(pedido, yerba.id(), 3);

        var respuesta = esperarRespuesta(pedido);
        assertThat(encabezado(respuesta, "tipo")).isEqualTo("StockReservado");
        assertThat(stock(yerba)).isEqualTo(7);
    }

    @Test
    void siNoAlcanzaPublicaStockRechazadoConElMotivo() throws Exception {
        var azucar = productos.guardar(Producto.nuevo("Azúcar", null, new BigDecimal("1200.00"), 1));
        var pedido = UUID.randomUUID().toString();

        publicarPedidoCreado(pedido, azucar.id(), 5);

        var respuesta = esperarRespuesta(pedido);
        assertThat(encabezado(respuesta, "tipo")).isEqualTo("StockRechazado");
        assertThat((String) JsonPath.read(respuesta.value(), "$.motivo")).contains("Azúcar");
        assertThat(stock(azucar)).isEqualTo(1);
    }

    @Test
    void elMismoEventoDosVecesDescuentaUnaSolaVez() throws Exception {
        var cafe = productos.guardar(Producto.nuevo("Café", null, new BigDecimal("9000.00"), 10));
        var pedido = UUID.randomUUID().toString();

        publicarPedidoCreado(0, pedido, cafe.id(), 4);
        publicarPedidoCreado(0, pedido, cafe.id(), 4);
        // Otro pedido en la misma partición se procesa recién cuando terminaron los dos anteriores.
        var testigo = UUID.randomUUID().toString();
        publicarPedidoCreado(0, testigo, cafe.id(), 1);

        esperarRespuesta(testigo);
        esperarRespuesta(pedido);

        assertThat(stock(cafe)).isEqualTo(5);
    }

    @Test
    void alCancelarseElPedidoDevuelveElStock() throws Exception {
        var mate = productos.guardar(Producto.nuevo("Mate", null, new BigDecimal("15000.00"), 4));
        var pedido = UUID.randomUUID().toString();
        publicarPedidoCreado(pedido, mate.id(), 3);
        esperarRespuesta(pedido);

        var cancelacion = new ProducerRecord<>(topicoDePedidos, pedido, """
                {"pedidoId": "%s", "ocurridoEn": "2026-12-12T15:05:00Z"}""".formatted(pedido));
        cancelacion.headers().add("tipo", "PedidoCancelado".getBytes(StandardCharsets.UTF_8));
        kafka.send(cancelacion).get();

        await().atMost(Duration.ofSeconds(20)).until(() -> stock(mate), is(4));
    }

    @Test
    void laRespuestaContinuaLaTrazaDelPedido() throws Exception {
        var termo = productos.guardar(Producto.nuevo("Termo", null, new BigDecimal("30000.00"), 2));
        var pedido = UUID.randomUUID().toString();
        var trazaId = "4bf92f3577b34da6a3ce929d0e0e4736";

        publicarPedidoCreado(null, pedido, termo.id(), 1, "00-" + trazaId + "-00f067aa0ba902b7-01");

        // traceparent = versión-trazaId-spanId-flags: misma traza, con un span propio de la publicación.
        assertThat(encabezado(esperarRespuesta(pedido), "traceparent")).startsWith("00-" + trazaId + "-")
                .doesNotContain("00f067aa0ba902b7");
    }

    private void publicarPedidoCreado(String pedidoId, String productoId, int cantidad) throws Exception {
        publicarPedidoCreado(null, pedidoId, productoId, cantidad);
    }

    private void publicarPedidoCreado(Integer particion, String pedidoId, String productoId, int cantidad)
            throws Exception {
        publicarPedidoCreado(particion, pedidoId, productoId, cantidad, null);
    }

    private void publicarPedidoCreado(Integer particion, String pedidoId, String productoId, int cantidad,
            String traceparent) throws Exception {
        var registro = new ProducerRecord<>(topicoDePedidos, particion, pedidoId, """
                {"pedidoId": "%s", "items": [{"productoId": "%s", "cantidad": %d}],
                 "ocurridoEn": "2026-12-12T15:00:00Z", "campoNuevo": "se ignora"}
                """.formatted(pedidoId, productoId, cantidad));
        registro.headers().add("tipo", "PedidoCreado".getBytes(StandardCharsets.UTF_8));
        if (traceparent != null) {
            registro.headers().add("traceparent", traceparent.getBytes(StandardCharsets.UTF_8));
        }
        kafka.send(registro).get();
    }

    private int stock(Producto producto) {
        return productos.buscarPorId(producto.id()).orElseThrow().stock();
    }

    private ConsumerRecord<String, String> esperarRespuesta(String clave) {
        var propiedades = new Properties();
        propiedades.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (var consumidor = consumidores.createConsumer("test-" + UUID.randomUUID(), null, null, propiedades)) {
            consumidor.subscribe(List.of(topicoDeCatalogo));
            var vistos = new ArrayList<ConsumerRecord<String, String>>();
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                consumidor.poll(Duration.ofMillis(500)).forEach(vistos::add);
                return vistos.stream().anyMatch(r -> clave.equals(r.key()));
            });
            var delPedido = vistos.stream().filter(r -> clave.equals(r.key())).toList();
            assertThat(delPedido).as("respuestas del catálogo al pedido %s", clave).hasSize(1);
            return delPedido.getFirst();
        }
    }

    private static String encabezado(ConsumerRecord<String, String> registro, String nombre) {
        var valor = registro.headers().lastHeader(nombre);
        return valor == null ? null : new String(valor.value(), StandardCharsets.UTF_8);
    }
}
