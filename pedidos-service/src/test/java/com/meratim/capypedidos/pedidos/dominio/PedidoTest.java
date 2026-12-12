package com.meratim.capypedidos.pedidos.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class PedidoTest {

    private static final Instant AHORA = Instant.parse("2026-12-12T10:00:00Z");

    @Test
    void unPedidoNuevoNacePendiente() {
        var pedido = Pedido.nuevo(List.of(new ItemPedido("p1", 2)), AHORA);

        assertThat(pedido.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(pedido.creadoEn()).isEqualTo(AHORA);
        assertThat(pedido.id()).isNotNull();
    }

    @Test
    void rechazaUnPedidoSinItems() {
        assertThatThrownBy(() -> Pedido.nuevo(List.of(), AHORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("al menos un ítem");
    }

    @Test
    void rechazaUnProductoRepetido() {
        var items = List.of(new ItemPedido("p1", 1), new ItemPedido("p1", 3));

        assertThatThrownBy(() -> Pedido.nuevo(items, AHORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repetido");
    }

    @Test
    void rechazaUnaCantidadCeroONegativa() {
        assertThatThrownBy(() -> new ItemPedido("p1", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void losItemsNoSePuedenModificarDesdeAfuera() {
        var pedido = Pedido.nuevo(List.of(new ItemPedido("p1", 1)), AHORA);

        assertThatThrownBy(() -> pedido.items().add(new ItemPedido("p2", 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
