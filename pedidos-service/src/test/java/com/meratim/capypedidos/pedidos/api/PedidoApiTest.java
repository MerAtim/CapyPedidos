package com.meratim.capypedidos.pedidos.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.meratim.capypedidos.pedidos.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Prueba la API de punta a punta contra un PostgreSQL real, con las migraciones de Flyway. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PedidoApiTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void creaUnPedidoPendienteYLoDevuelvePorSuId() throws Exception {
        var creado = mvc.post().uri("/api/pedidos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"items": [{"productoId": "p1", "cantidad": 2}, {"productoId": "p2", "cantidad": 1}]}
                        """)
                .exchange();

        assertThat(creado).hasStatus(HttpStatus.CREATED).containsHeader("Location");
        String id = JsonPath.read(creado.getResponse().getContentAsString(), "$.id");

        var obtenido = mvc.get().uri("/api/pedidos/{id}", id).exchange();
        assertThat(obtenido).hasStatusOk().bodyJson().extractingPath("$.estado").isEqualTo("PENDIENTE");
        assertThat(obtenido).bodyJson().extractingPath("$.items.length()").isEqualTo(2);
    }

    @Test
    void responde400SiUnProductoEstaRepetido() {
        assertThat(mvc.post().uri("/api/pedidos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"items": [{"productoId": "p1", "cantidad": 1}, {"productoId": "p1", "cantidad": 2}]}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").asString().contains("repetido");
    }

    @Test
    void responde400SiNoHayItems() {
        assertThat(mvc.post().uri("/api/pedidos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"items": []}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void responde404SiElPedidoNoExiste() {
        assertThat(mvc.get().uri("/api/pedidos/{id}", UUID.randomUUID()))
                .hasStatus(HttpStatus.NOT_FOUND);
    }
}
