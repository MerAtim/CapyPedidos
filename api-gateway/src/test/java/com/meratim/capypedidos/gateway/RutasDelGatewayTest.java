package com.meratim.capypedidos.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * El gateway de verdad, con el catálogo y pedidos simulados con WireMock. En vez de Eureka,
 * el discovery client simple le dice dónde está cada servicio, y los tokens los firma
 * {@link TokensDePrueba} en lugar de Keycloak.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RutasDelGatewayTest {

    static final WireMockServer CATALOGO = new WireMockServer(wireMockConfig().dynamicPort());
    static final WireMockServer PEDIDOS = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        CATALOGO.start();
        PEDIDOS.start();
    }

    @DynamicPropertySource
    static void ubicarServicios(DynamicPropertyRegistry propiedades) {
        propiedades.add("spring.cloud.discovery.client.simple.instances.catalogo-service[0].uri", CATALOGO::baseUrl);
        propiedades.add("spring.cloud.discovery.client.simple.instances.pedidos-service[0].uri", PEDIDOS::baseUrl);
    }

    @AfterAll
    static void apagar() {
        CATALOGO.stop();
        PEDIDOS.stop();
    }

    @Value("${local.server.port}")
    int puerto;

    /** En lugar del decodificador que le pide las claves a Keycloak. */
    @TestBean
    ReactiveJwtDecoder decodificadorDeTokens;

    static ReactiveJwtDecoder decodificadorDeTokens() {
        return TokensDePrueba.decodificador();
    }

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void simularServicios() {
        CATALOGO.resetAll();
        PEDIDOS.resetAll();
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(okJson("[{\"id\": \"p1\"}]")));
        CATALOGO.stubFor(post("/api/productos").willReturn(okJson("{\"id\": \"p2\"}")));
        PEDIDOS.stubFor(get(urlPathEqualTo("/api/pedidos")).willReturn(okJson("[{\"id\": \"x1\"}]")));
    }

    @Test
    void ruteaCadaApiASuServicio() throws Exception {
        assertThat(pedir("/api/productos").body()).contains("p1");
        assertThat(pedir("/api/pedidos", TokensDePrueba.de("clara", "CLIENTE")).body()).contains("x1");
    }

    @Test
    void elCatalogoSeConsultaSinIniciarSesion() throws Exception {
        assertThat(pedir("/api/productos").statusCode()).isEqualTo(200);
    }

    @Test
    void sinTokenLosPedidosResponden401YNoLleganAlServicio() throws Exception {
        assertThat(pedir("/api/pedidos").statusCode()).isEqualTo(401);
        PEDIDOS.verify(0, getRequestedFor(urlPathEqualTo("/api/pedidos")));
    }

    @Test
    void elTokenSigueViajeHastaElServicio() throws Exception {
        var token = TokensDePrueba.de("clara", "CLIENTE");

        pedir("/api/pedidos", token);

        PEDIDOS.verify(getRequestedFor(urlPathEqualTo("/api/pedidos"))
                .withHeader("Authorization", equalTo("Bearer " + token)));
    }

    @Test
    void rechazaTokensFalsificadosVencidosODeOtroEmisor() throws Exception {
        assertThat(pedir("/api/pedidos", TokensDePrueba.falsificado("clara", "CLIENTE")).statusCode()).isEqualTo(401);
        assertThat(pedir("/api/pedidos", TokensDePrueba.vencido("clara", "CLIENTE")).statusCode()).isEqualTo(401);
        assertThat(pedir("/api/pedidos", TokensDePrueba.deOtroEmisor("clara", "CLIENTE")).statusCode())
                .isEqualTo(401);
        PEDIDOS.verify(0, getRequestedFor(urlPathEqualTo("/api/pedidos")));
    }

    @Test
    void soloUnAdministradorModificaElCatalogo() throws Exception {
        assertThat(enviar("/api/productos", TokensDePrueba.de("clara", "CLIENTE")).statusCode()).isEqualTo(403);
        CATALOGO.verify(0, postRequestedFor(urlPathEqualTo("/api/productos")));

        assertThat(enviar("/api/productos", TokensDePrueba.de("admin", "ADMIN")).statusCode()).isEqualTo(200);
        CATALOGO.verify(1, postRequestedFor(urlPathEqualTo("/api/productos")));
    }

    @Test
    void soloUnAdministradorVeLosProductosDadosDeBaja() throws Exception {
        CATALOGO.stubFor(get("/api/productos/dados-de-baja").willReturn(okJson("[]")));

        assertThat(pedir("/api/productos/dados-de-baja").statusCode()).isEqualTo(401);
        assertThat(pedir("/api/productos/dados-de-baja", TokensDePrueba.de("clara", "CLIENTE")).statusCode())
                .isEqualTo(403);
        assertThat(pedir("/api/productos/dados-de-baja", TokensDePrueba.de("admin", "ADMIN")).statusCode())
                .isEqualTo(200);
    }

    @Test
    void soloUnClienteCreaPedidos() throws Exception {
        PEDIDOS.stubFor(post("/api/pedidos").willReturn(okJson("{\"id\": \"x2\"}")));

        assertThat(enviar("/api/pedidos", TokensDePrueba.de("admin", "ADMIN")).statusCode()).isEqualTo(403);
        PEDIDOS.verify(0, postRequestedFor(urlPathEqualTo("/api/pedidos")));

        assertThat(enviar("/api/pedidos", TokensDePrueba.de("clara", "CLIENTE")).statusCode()).isEqualTo(200);
        PEDIDOS.verify(1, postRequestedFor(urlPathEqualTo("/api/pedidos")));
    }

    @Test
    void unUsuarioSinRolDeClienteNoPuedePedir() throws Exception {
        assertThat(pedir("/api/pedidos", TokensDePrueba.de("sin-rol")).statusCode()).isEqualTo(403);
    }

    @Test
    void traeLaEspecificacionOpenApiDeCadaServicio() throws Exception {
        CATALOGO.stubFor(get("/v3/api-docs").willReturn(okJson("{\"info\": {\"title\": \"Catálogo\"}}")));
        PEDIDOS.stubFor(get("/v3/api-docs").willReturn(okJson("{\"info\": {\"title\": \"Pedidos\"}}")));

        assertThat(pedir("/docs/catalogo/v3/api-docs").body()).contains("Catálogo");
        assertThat(pedir("/docs/pedidos/v3/api-docs").body()).contains("Pedidos");
    }

    @Test
    void elSwaggerUiOfreceAmbosServicios() throws Exception {
        var configuracion = pedir("/v3/api-docs/swagger-config");

        assertThat(configuracion.statusCode()).isEqualTo(200);
        assertThat(configuracion.body()).contains("/docs/catalogo/v3/api-docs", "/docs/pedidos/v3/api-docs");
    }

    private HttpResponse<String> pedir(String ruta) throws Exception {
        return http.send(solicitud(ruta).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> pedir(String ruta, String token) throws Exception {
        return http.send(solicitud(ruta).header("Authorization", "Bearer " + token).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> enviar(String ruta, String token) throws Exception {
        var cuerpo = HttpRequest.BodyPublishers.ofString("{\"nombre\": \"Mate\", \"precio\": 15000, \"stock\": 1}");
        return http.send(solicitud(ruta).header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json").POST(cuerpo).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder solicitud(String ruta) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta));
    }
}
