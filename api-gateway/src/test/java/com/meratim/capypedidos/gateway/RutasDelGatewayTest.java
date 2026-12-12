package com.meratim.capypedidos.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * El gateway de verdad, con el catálogo y pedidos simulados con WireMock. En vez de Eureka,
 * el discovery client simple le dice dónde está cada servicio.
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

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void ruteaCadaApiASuServicio() throws Exception {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(okJson("[{\"id\": \"p1\"}]")));
        PEDIDOS.stubFor(get(urlPathEqualTo("/api/pedidos")).willReturn(okJson("[{\"id\": \"x1\"}]")));

        assertThat(pedir("/api/productos").body()).contains("p1");
        assertThat(pedir("/api/pedidos").body()).contains("x1");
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
        var pedido = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta)).build();
        return http.send(pedido, HttpResponse.BodyHandlers.ofString());
    }
}
