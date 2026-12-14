package com.meratim.capypedidos.pedidos.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.meratim.capypedidos.pedidos.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** La especificación OpenAPI se genera sola desde los controladores: este test cuida que no se rompa. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DocumentacionApiTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void publicaLaEspecificacionConLosEndpointsYSusErrores() {
        var especificacion = assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk().bodyJson();

        especificacion.extractingPath("$.info.title").isEqualTo("Pedidos - CapyPedidos");
        especificacion.extractingPath("$.paths['/api/pedidos'].post.responses").asMap()
                .containsKeys("201", "400", "409", "422", "503");
        especificacion.extractingPath("$.paths['/api/pedidos/{id}/cancelacion'].post.responses").asMap()
                .containsKeys("200", "404", "409");
        especificacion.extractingPath("$.components.schemas.PedidoResponse.properties.estado.enum").asArray()
                .contains("PENDIENTE", "CONFIRMADO", "RECHAZADO", "CANCELADO");
        especificacion.extractingPath("$.paths['/api/pedidos'].get.responses").asMap().containsKeys("200", "401");
        especificacion.extractingPath("$.paths['/api/pedidos'].get.security[0]").asMap().containsKey("keycloak");
        especificacion.extractingPath("$.components.securitySchemes.keycloak.flows.authorizationCode.authorizationUrl")
                .asString().endsWith("/realms/capypedidos/protocol/openid-connect/auth");
        // El usuario autenticado lo pone Spring: no tiene que aparecer como un parámetro más.
        especificacion.extractingPath("$.paths['/api/pedidos'].get").asMap().doesNotContainKey("parameters");
    }
}
