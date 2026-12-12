package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.meratim.capypedidos.pedidos.TestcontainersConfiguration;
import com.meratim.capypedidos.pedidos.aplicacion.Catalogo;
import com.meratim.capypedidos.pedidos.aplicacion.CatalogoNoDisponibleException;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Prueba el cliente Feign contra un catálogo simulado con WireMock. */
@SpringBootTest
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

    @BeforeEach
    void limpiar() {
        CATALOGO.resetAll();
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
    void unErrorDelCatalogoSeTraduceANoDisponible() {
        CATALOGO.stubFor(get(urlPathEqualTo("/api/productos")).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> catalogo.buscar(List.of("p1")))
                .isInstanceOf(CatalogoNoDisponibleException.class);
    }
}
