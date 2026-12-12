package com.meratim.capypedidos.pedidos.infraestructura.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;

import com.jayway.jsonpath.JsonPath;
import com.meratim.capypedidos.pedidos.TestcontainersConfiguration;
import com.meratim.capypedidos.pedidos.aplicacion.Catalogo;
import com.meratim.capypedidos.pedidos.aplicacion.ProductoCatalogo;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** De punta a punta: el pedido entra por la API, pasa por el outbox y llega a Kafka. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PublicacionDeEventosTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ConsumerFactory<String, String> consumidores;

    @Autowired
    OutboxRepository outbox;

    @Value("${capypedidos.topicos.pedidos}")
    String topico;

    @MockitoBean
    Catalogo catalogo;

    @Test
    void alCrearUnPedidoPublicaPedidoCreadoEnKafka() throws Exception {
        given(catalogo.buscar(anyCollection()))
                .willReturn(List.of(new ProductoCatalogo("yerba", "Yerba", new BigDecimal("4500.50"), 10)));

        var respuesta = mvc.post().uri("/api/pedidos").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"items": [{"productoId": "yerba", "cantidad": 2}]}
                        """)
                .exchange();
        String pedidoId = JsonPath.read(respuesta.getResponse().getContentAsString(), "$.id");

        var mensaje = esperarMensaje(pedidoId);

        assertThat(encabezado(mensaje, "tipo")).isEqualTo("PedidoCreado");
        assertThat(encabezado(mensaje, "evento-id")).isNotBlank();
        assertThat((String) JsonPath.read(mensaje.value(), "$.items[0].productoId")).isEqualTo("yerba");
        assertThat((Integer) JsonPath.read(mensaje.value(), "$.items[0].cantidad")).isEqualTo(2);
        assertThat(outbox.findAll()).filteredOn(e -> e.clave().equals(pedidoId))
                .singleElement().satisfies(e -> assertThat(e.publicadoEn()).isNotNull());
    }

    private ConsumerRecord<String, String> esperarMensaje(String clave) {
        var propiedades = new Properties();
        propiedades.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (var consumidor = consumidores.createConsumer("test-" + UUID.randomUUID(), null, null, propiedades)) {
            consumidor.subscribe(List.of(topico));
            var limite = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            var vistos = new ArrayList<String>();
            while (System.nanoTime() < limite) {
                for (var registro : consumidor.poll(Duration.ofMillis(500))) {
                    if (clave.equals(registro.key())) {
                        return registro;
                    }
                    vistos.add(registro.key());
                }
            }
            throw new AssertionError("No llegó el evento del pedido " + clave + "; llegaron: " + vistos);
        }
    }

    private static String encabezado(ConsumerRecord<String, String> registro, String nombre) {
        var valor = registro.headers().lastHeader(nombre);
        return valor == null ? null : new String(valor.value(), StandardCharsets.UTF_8);
    }
}
