package com.meratim.capypedidos.catalogo.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.meratim.capypedidos.catalogo.TestcontainersConfiguration;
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

        especificacion.extractingPath("$.info.title").isEqualTo("Catálogo - CapyPedidos");
        especificacion.extractingPath("$.servers[0].url").isEqualTo("/");
        especificacion.extractingPath("$.paths['/api/productos'].post.responses").asMap().containsKeys("201", "400");
        especificacion.extractingPath("$.paths['/api/productos/{id}'].get.responses").asMap().containsKeys("200", "404");
        especificacion.extractingPath("$.paths['/api/productos'].post.security[0]").asMap().containsKey("keycloak");
        especificacion.extractingPath("$.paths['/api/productos'].post.responses").asMap().containsKeys("401", "403");
        especificacion.extractingPath("$.paths['/api/productos'].get").asMap().doesNotContainKey("security");
    }

    @Test
    void sirveSwaggerUi() {
        assertThat(mvc.get().uri("/swagger-ui/index.html")).hasStatusOk();
    }
}
