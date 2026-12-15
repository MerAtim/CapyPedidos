package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.badRequest;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.meratim.capypedidos.pedidos.TestcontainersConfiguration;
import com.meratim.capypedidos.pedidos.aplicacion.Catalogo;
import com.meratim.capypedidos.pedidos.aplicacion.CatalogoNoDisponibleException;
import com.meratim.capypedidos.pedidos.aplicacion.ProductoCatalogo;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Prueba el cliente Feign y su resiliencia contra un catálogo simulado con WireMock. */
@SpringBootTest(properties = "resilience4j.retry.instances.catalogo.wait-duration=10ms")
@Import(TestcontainersConfiguration.class)
class CatalogoHttpTest {

    static final WireMockServer CATALOGO = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        CATALOGO.start();
    }

    @DynamicPropertySource
    static void apuntarAlCatalogoSimulado(DynamicPropertyRegistry propiedades) {
        // Con una url fija Feign no pasa por Eureka: le habla directo a WireMock.
        propiedades.add("spring.cloud.openfeign.client.config.catalogo-service.url", CATALOGO::baseUrl);
    }

    @AfterAll
    static void apagar() {
        CATALOGO.stop();
    }

    @Autowired
    Catalogo catalogo;

    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    @BeforeEach
    void limpiar() {
        CATALOGO.resetAll();
        circuitBreakers.circuitBreaker(CatalogoHttp.NOMBRE).reset();
    }

    private int llamadasRecibidas() {
        return CATALOGO.getAllServeEvents().size();
    }

    @Test
    void traeLosProductosEnUnaSolaLlamada() {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(okJson("""
                [{"id": "p1", "nombre": "Yerba", "precio": 4500.50, "stock": 10, "descripcion": "1 kg"}]
                """)));

        var productos = catalogo.buscar(List.of("p1", "p2"));

        assertThat(productos).singleElement().satisfies(p -> {
            assertThat(p.id()).isEqualTo("p1");
            assertThat(p.precio()).isEqualByComparingTo("4500.50");
        });
        assertThat(CATALOGO.getAllServeEvents()).hasSize(1);
        assertThat(CATALOGO.getAllServeEvents().getFirst().getRequest().queryParameter("ids").values())
                .containsExactlyInAnyOrder("p1", "p2");
    }

    @Test
    void sabeSiUnProductoSeDioDeBaja() {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(okJson("""
                [{"id": "p1", "nombre": "Yerba", "precio": 4500.50, "stock": 10, "activo": false},
                 {"id": "p2", "nombre": "Mate", "precio": 12000, "stock": 3}]
                """)));

        var productos = catalogo.buscar(List.of("p1", "p2"));

        assertThat(productos).extracting(ProductoCatalogo::id, ProductoCatalogo::disponible)
                .containsExactlyInAnyOrder(tuple("p1", false), tuple("p2", true));
    }

    @Test
    void siElCatalogoSigueFallandoReintentaTresVecesYSeRinde() {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> catalogo.buscar(List.of("p1")))
                .isInstanceOf(CatalogoNoDisponibleException.class);
        assertThat(llamadasRecibidas()).isEqualTo(3);
    }

    @Test
    void unaFallaPasajeraSeResuelveReintentando() {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).inScenario("pasajera")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(503))
                .willSetStateTo("recuperado"));
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).inScenario("pasajera")
                .whenScenarioStateIs("recuperado")
                .willReturn(okJson("[]")));

        assertThat(catalogo.buscar(List.of("p1"))).isEmpty();
        assertThat(llamadasRecibidas()).isEqualTo(2);
    }

    @Test
    void unErrorDelClienteNoSeReintentaNiAbreElCircuito() {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(badRequest()));

        assertThatThrownBy(() -> catalogo.buscar(List.of("p1")))
                .isInstanceOf(CatalogoNoDisponibleException.class);
        assertThat(llamadasRecibidas()).isEqualTo(1);
        assertThat(circuitBreakers.circuitBreaker(CatalogoHttp.NOMBRE).getMetrics().getNumberOfFailedCalls())
                .isZero();
    }

    @Test
    void conElCircuitoAbiertoFallaAlInstanteSinLlamarAlCatalogo() {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(aResponse().withStatus(500)));
        var breaker = circuitBreakers.circuitBreaker(CatalogoHttp.NOMBRE);

        // Dos pedidos fallidos suman al menos 5 intentos, todos con error: el circuito se abre.
        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> catalogo.buscar(List.of("p1"))).isInstanceOf(CatalogoNoDisponibleException.class);
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        int antes = llamadasRecibidas();
        assertThatThrownBy(() -> catalogo.buscar(List.of("p1")))
                .isInstanceOf(CatalogoNoDisponibleException.class)
                .hasCauseInstanceOf(CallNotPermittedException.class);
        assertThat(llamadasRecibidas()).isEqualTo(antes);
    }
}
