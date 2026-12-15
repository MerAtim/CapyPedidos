package com.meratim.capypedidos.catalogo.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.meratim.capypedidos.catalogo.TestcontainersConfiguration;
import com.meratim.capypedidos.catalogo.dominio.Producto;
import com.meratim.capypedidos.catalogo.dominio.ProductoDuplicadoException;
import com.meratim.capypedidos.catalogo.dominio.ProductoRepositorio;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Prueba la API de punta a punta contra un MongoDB real en un contenedor. */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProductoApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ProductoRepositorio productos;

    private static final RequestPostProcessor ADMIN = como("id-del-admin", "ADMIN");

    /** Un token como los de Keycloak: el usuario en {@code sub} y los roles en {@code realm_access}. */
    private static RequestPostProcessor como(String usuario, String... roles) {
        return jwt().jwt(token -> token.subject(usuario).claim("realm_access", Map.of("roles", List.of(roles))))
                .authorities(new RolesDeKeycloak());
    }

    @Test
    void creaUnProductoYLoDevuelvePorSuId() throws Exception {
        var creado = mvc.post().uri("/api/productos").with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre": "Yerba mate", "descripcion": "1 kg", "precio": 4500.50, "stock": 12}
                        """)
                .exchange();

        assertThat(creado).hasStatus(HttpStatus.CREATED).containsHeader("Location");
        String id = JsonPath.read(creado.getResponse().getContentAsString(), "$.id");

        assertThat(mvc.get().uri("/api/productos/{id}", id))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.precio").isEqualTo(4500.50);
    }

    @Test
    void buscaVariosProductosPorIdEnUnaSolaConsulta() throws Exception {
        String yerba = crearProducto("Yerba", "4500.00");
        String azucar = crearProducto("Azúcar", "1200.00");

        assertThat(mvc.get().uri("/api/productos?ids={a},{b},{c}", yerba, azucar, "no-existe"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].id").asArray().containsExactlyInAnyOrder(yerba, azucar);
    }

    private String crearProducto(String nombre, String precio) throws Exception {
        var respuesta = mvc.post().uri("/api/productos").with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre": "%s", "precio": %s, "stock": 5}
                        """.formatted(nombre, precio))
                .exchange();
        return JsonPath.read(respuesta.getResponse().getContentAsString(), "$.id");
    }

    @Test
    void responde404SiElProductoNoExiste() {
        assertThat(mvc.get().uri("/api/productos/{id}", "no-existe"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.detail").asString().contains("no-existe");
    }

    @Test
    void responde400SiFaltanDatos() {
        assertThat(mvc.post().uri("/api/productos").with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre": "", "precio": -1}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void consultarElCatalogoNoRequiereIniciarSesion() {
        assertThat(mvc.get().uri("/api/productos")).hasStatusOk();
    }

    @Test
    void crearUnProductoSinTokenResponde401() {
        assertThat(mvc.post().uri("/api/productos").contentType(MediaType.APPLICATION_JSON).content("""
                {"nombre": "Mate", "precio": 15000, "stock": 1}
                """)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void noCreaUnProductoConElNombreDeOtroAunqueCambienMayusculasAcentosYEspacios() throws Exception {
        String existente = crearProducto("Dulce de leche repostero", "5200.00");

        var respuesta = mvc.post().uri("/api/productos").with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre": "  dulce de LÉCHE   repostero ", "precio": 6000, "stock": 3}
                        """)
                .exchange();

        assertThat(respuesta).hasStatus(HttpStatus.CONFLICT);
        assertThat(respuesta).bodyJson().extractingPath("$.detail").asString()
                .contains("Dulce de leche repostero", "reponé");
        assertThat(respuesta).bodyJson().extractingPath("$.idExistente").isEqualTo(existente);
    }

    @Test
    void elIndiceUnicoFrenaUnNombreRepetidoAunqueNoPasePorElChequeo() {
        productos.guardar(Producto.nuevo("Mate imperial", null, new BigDecimal("20000.00"), 1));

        assertThatThrownBy(() -> productos.guardar(
                Producto.nuevo("MATE IMPERIAL", null, new BigDecimal("21000.00"), 1)))
                .isInstanceOf(ProductoDuplicadoException.class);
    }

    @Test
    void reponeElStockDeUnProductoExistente() throws Exception {
        String bombilla = crearProducto("Bombilla de alpaca pico loro", "6900.00");

        assertThat(mvc.post().uri("/api/productos/{id}/reposiciones", bombilla).with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cantidad": 20}
                        """))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.stock").isEqualTo(25);
        assertThat(mvc.get().uri("/api/productos/{id}", bombilla))
                .bodyJson()
                .extractingPath("$.stock").isEqualTo(25);
    }

    @Test
    void reponerRechazaUnaCantidadQueNoSeaPositiva() throws Exception {
        String termo = crearProducto("Termo de vidrio", "18000.00");

        assertThat(mvc.post().uri("/api/productos/{id}/reposiciones", termo).with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cantidad": 0}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void reponerUnProductoQueNoExisteResponde404() {
        assertThat(mvc.post().uri("/api/productos/{id}/reposiciones", "no-existe").with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cantidad": 5}
                        """))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void unClienteNoPuedeReponerStock() throws Exception {
        String yerba = crearProducto("Yerba barbacuá", "4800.00");

        assertThat(mvc.post().uri("/api/productos/{id}/reposiciones", yerba).with(como("id-de-clara", "CLIENTE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cantidad": 5}
                        """))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void unClienteNoPuedeCrearProductos() {
        assertThat(mvc.post().uri("/api/productos").with(como("id-de-clara", "CLIENTE"))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"nombre": "Mate", "precio": 15000, "stock": 1}
                        """)).hasStatus(HttpStatus.FORBIDDEN);
    }
}
