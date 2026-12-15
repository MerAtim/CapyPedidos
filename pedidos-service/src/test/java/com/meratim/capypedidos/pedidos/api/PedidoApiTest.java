package com.meratim.capypedidos.pedidos.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.jayway.jsonpath.JsonPath;
import com.meratim.capypedidos.pedidos.TestcontainersConfiguration;
import com.meratim.capypedidos.pedidos.aplicacion.Catalogo;
import com.meratim.capypedidos.pedidos.aplicacion.CatalogoNoDisponibleException;
import com.meratim.capypedidos.pedidos.aplicacion.ProductoCatalogo;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Prueba la API contra un PostgreSQL real, con las migraciones de Flyway. El catálogo se
 * reemplaza por un doble: cómo se le habla por HTTP se prueba en CatalogoHttpTest.
 *
 * <p>Los usuarios se simulan con tokens JWT que tienen los roles donde los pone Keycloak, así que
 * también se prueba cómo se leen esos roles. Que el token esté bien firmado lo verifica Spring.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PedidoApiTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    Catalogo catalogo;

    private static final RequestPostProcessor CLARA = como("id-de-clara", "CLIENTE");
    private static final RequestPostProcessor OTRO = como("id-de-otro", "CLIENTE");
    private static final RequestPostProcessor ADMIN = como("id-del-admin", "ADMIN");

    /** Un token como los de Keycloak: el usuario en {@code sub} y los roles en {@code realm_access}. */
    private static RequestPostProcessor como(String usuario, String... roles) {
        return jwt().jwt(token -> token.subject(usuario).claim("realm_access", Map.of("roles", List.of(roles))))
                .authorities(new RolesDeKeycloak());
    }

    private void enCatalogo(ProductoCatalogo... productos) {
        given(catalogo.buscar(anyCollection())).willReturn(List.of(productos));
    }

    private static ProductoCatalogo producto(String id, String precio, int stock) {
        return new ProductoCatalogo(id, id, new BigDecimal(precio), stock);
    }

    private MockMvcTester.MockMvcRequestBuilder pedir(String json) {
        return mvc.post().uri("/api/pedidos").with(CLARA).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    void creaUnPedidoConPreciosYTotalYLoDevuelvePorSuId() throws Exception {
        enCatalogo(producto("p1", "4500.50", 10), producto("p2", "1200.00", 5));

        var creado = pedir("""
                {"items": [{"productoId": "p1", "cantidad": 2}, {"productoId": "p2", "cantidad": 1}]}
                """).exchange();

        assertThat(creado).hasStatus(HttpStatus.CREATED).containsHeader("Location");
        String id = JsonPath.read(creado.getResponse().getContentAsString(), "$.id");

        var obtenido = mvc.get().uri("/api/pedidos/{id}", id).with(CLARA).exchange();
        assertThat(obtenido).hasStatusOk().bodyJson().extractingPath("$.estado").isEqualTo("PENDIENTE");
        assertThat(obtenido).bodyJson().extractingPath("$.total").isEqualTo(10201.00);
        assertThat(obtenido).bodyJson().extractingPath("$.items[0].precioUnitario").isEqualTo(4500.50);
    }

    @Test
    void responde422SiUnProductoNoExiste() {
        enCatalogo(producto("p1", "10.00", 10));

        assertThat(pedir("""
                {"items": [{"productoId": "p1", "cantidad": 1}, {"productoId": "fantasma", "cantidad": 1}]}
                """))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson().extractingPath("$.detail").asString().contains("fantasma");
    }

    @Test
    void responde409SiNoAlcanzaElStock() {
        enCatalogo(producto("p1", "10.00", 1));

        assertThat(pedir("""
                {"items": [{"productoId": "p1", "cantidad": 5}]}
                """))
                .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void responde503SiElCatalogoNoEstaDisponible() {
        given(catalogo.buscar(anyCollection())).willThrow(new CatalogoNoDisponibleException(new RuntimeException()));

        assertThat(pedir("""
                {"items": [{"productoId": "p1", "cantidad": 1}]}
                """))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void responde400SiUnProductoEstaRepetido() {
        enCatalogo(producto("p1", "10.00", 10));

        assertThat(pedir("""
                {"items": [{"productoId": "p1", "cantidad": 1}, {"productoId": "p1", "cantidad": 2}]}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").asString().contains("repetido");
    }

    @Test
    void responde400SiNoHayItems() {
        assertThat(pedir("""
                {"items": []}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void responde404SiElPedidoNoExiste() {
        assertThat(mvc.get().uri("/api/pedidos/{id}", UUID.randomUUID()).with(CLARA))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void cancelaUnPedidoYNoDejaCancelarloDosVeces() throws Exception {
        enCatalogo(producto("p1", "100.00", 10));
        var creado = pedir("""
                {"items": [{"productoId": "p1", "cantidad": 1}]}
                """).exchange();
        String id = JsonPath.read(creado.getResponse().getContentAsString(), "$.id");

        assertThat(mvc.post().uri("/api/pedidos/{id}/cancelacion", id).with(CLARA))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.estado").isEqualTo("CANCELADO");
        assertThat(mvc.post().uri("/api/pedidos/{id}/cancelacion", id).with(CLARA))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.detail").asString().contains("está CANCELADO");
    }

    @Test
    void cancelarUnPedidoQueNoExisteDa404() {
        assertThat(mvc.post().uri("/api/pedidos/{id}/cancelacion", UUID.randomUUID()).with(CLARA))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void sinTokenResponde401() {
        assertThat(mvc.get().uri("/api/pedidos")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.post().uri("/api/pedidos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unUsuarioSinRolDeClienteNoPuedePedir() {
        assertThat(mvc.get().uri("/api/pedidos").with(como("id-sin-rol")))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void unAdministradorNoPuedeCrearPedidos() {
        enCatalogo(producto("p1", "100.00", 10));

        assertThat(mvc.post().uri("/api/pedidos").with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"items": [{"productoId": "p1", "cantidad": 1}]}
                        """))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void otroClienteNoVeNiCancelaElPedidoYUnAdministradorSi() throws Exception {
        enCatalogo(producto("p1", "100.00", 10));
        var creado = pedir("""
                {"items": [{"productoId": "p1", "cantidad": 1}]}
                """).exchange();
        String id = JsonPath.read(creado.getResponse().getContentAsString(), "$.id");

        assertThat(mvc.get().uri("/api/pedidos/{id}", id).with(OTRO)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.post().uri("/api/pedidos/{id}/cancelacion", id).with(OTRO)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/pedidos").with(OTRO)).bodyJson()
                .extractingPath("$[*].id").asArray().doesNotContain(id);

        assertThat(mvc.get().uri("/api/pedidos/{id}", id).with(ADMIN)).hasStatusOk()
                .bodyJson().extractingPath("$.estado").isEqualTo("PENDIENTE");
        assertThat(mvc.get().uri("/api/pedidos").with(ADMIN)).bodyJson()
                .extractingPath("$[*].id").asArray().contains(id);
        assertThat(mvc.get().uri("/api/pedidos").with(CLARA)).bodyJson()
                .extractingPath("$[*].id").asArray().contains(id);
        assertThat(mvc.post().uri("/api/pedidos/{id}/cancelacion", id).with(ADMIN)).hasStatusOk()
                .bodyJson().extractingPath("$.estado").isEqualTo("CANCELADO");
    }
}
