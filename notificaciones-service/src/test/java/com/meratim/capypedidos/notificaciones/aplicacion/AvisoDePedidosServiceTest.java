package com.meratim.capypedidos.notificaciones.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AvisoDePedidosServiceTest {

    private final List<Notificacion> enviadas = new ArrayList<>();
    private final AvisoDePedidosService avisos = new AvisoDePedidosService(enviadas::add);

    @Test
    void alConfirmarseAvisaConElTotalEnPesos() {
        var pedido = UUID.randomUUID();

        avisos.pedidoConfirmado(pedido, new BigDecimal("9001.50"));

        assertThat(enviadas).singleElement().satisfies(n -> {
            assertThat(n.pedidoId()).isEqualTo(pedido);
            assertThat(n.asunto()).isEqualTo("Tu pedido está confirmado");
            assertThat(n.cuerpo()).contains("Total: $9.001,50");
        });
    }

    @Test
    void alRechazarseExplicaElMotivo() {
        avisos.pedidoRechazado(UUID.randomUUID(), "Stock insuficiente de Yerba");

        assertThat(enviadas).singleElement()
                .satisfies(n -> assertThat(n.cuerpo()).startsWith("Motivo: Stock insuficiente de Yerba"));
    }

    @Test
    void alCancelarseConfirmaQueNoSeCobra() {
        avisos.pedidoCancelado(UUID.randomUUID());

        assertThat(enviadas).singleElement().satisfies(n -> {
            assertThat(n.asunto()).isEqualTo("Cancelaste tu pedido");
            assertThat(n.cuerpo()).contains("no se te va a cobrar");
        });
    }
}
