package com.meratim.capypedidos.pedidos.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class PedidoTest {

    private static final Instant AHORA = Instant.parse("2026-12-12T10:00:00Z");
    private static final String CLARA = "id-de-clara";

    private static ItemPedido item(String producto, int cantidad, String precio) {
        return new ItemPedido(producto, cantidad, new BigDecimal(precio));
    }

    @Test
    void unPedidoNuevoNacePendiente() {
        var pedido = Pedido.nuevo(CLARA, List.of(item("p1", 2, "10.00")), AHORA);

        assertThat(pedido.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(pedido.creadoEn()).isEqualTo(AHORA);
        assertThat(pedido.id()).isNotNull();
    }

    @Test
    void unPedidoEsDelClienteQueLoHizo() {
        var pedido = Pedido.nuevo(CLARA, List.of(item("p1", 1, "10.00")), AHORA);

        assertThat(pedido.esDe(CLARA)).isTrue();
        assertThat(pedido.esDe("id-de-otro")).isFalse();
        assertThat(pedido.confirmar().esDe(CLARA)).as("el dueño no cambia con el estado").isTrue();
    }

    @Test
    void noSePuedeCrearUnPedidoSinCliente() {
        assertThatThrownBy(() -> Pedido.nuevo(" ", List.of(item("p1", 1, "10.00")), AHORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cliente");
    }

    @Test
    void elTotalEsLaSumaDeLosSubtotales() {
        var pedido = Pedido.nuevo(CLARA, List.of(item("p1", 3, "4500.50"), item("p2", 1, "1200.00")), AHORA);

        assertThat(pedido.total()).isEqualByComparingTo("14701.50");
    }

    @Test
    void rechazaUnPedidoSinItems() {
        assertThatThrownBy(() -> Pedido.nuevo(CLARA, List.of(), AHORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("al menos un ítem");
    }

    @Test
    void rechazaUnProductoRepetido() {
        var items = List.of(item("p1", 1, "10.00"), item("p1", 3, "10.00"));

        assertThatThrownBy(() -> Pedido.nuevo(CLARA, items, AHORA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repetido");
    }

    @Test
    void rechazaUnaCantidadCeroONegativa() {
        assertThatThrownBy(() -> item("p1", 0, "10.00"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaUnPrecioCeroONegativo() {
        assertThatThrownBy(() -> item("p1", 1, "0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precio");
    }

    @Test
    void losItemsNoSePuedenModificarDesdeAfuera() {
        var pedido = Pedido.nuevo(CLARA, List.of(item("p1", 1, "10.00")), AHORA);

        assertThatThrownBy(() -> pedido.items().add(item("p2", 1, "10.00")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void unPedidoPendienteSePuedeConfirmar() {
        var pedido = Pedido.nuevo(CLARA, List.of(item("p1", 1, "10.00")), AHORA).confirmar();

        assertThat(pedido.estado()).isEqualTo(EstadoPedido.CONFIRMADO);
        assertThat(pedido.motivoRechazo()).isNull();
    }

    @Test
    void alRechazarloGuardaElMotivo() {
        var pedido = Pedido.nuevo(CLARA, List.of(item("p1", 1, "10.00")), AHORA).rechazar("Sin stock de p1");

        assertThat(pedido.estado()).isEqualTo(EstadoPedido.RECHAZADO);
        assertThat(pedido.motivoRechazo()).isEqualTo("Sin stock de p1");
    }

    @Test
    void unRechazoSinMotivoNoEsValido() {
        var pedido = Pedido.nuevo(CLARA, List.of(item("p1", 1, "10.00")), AHORA);

        assertThatThrownBy(() -> pedido.rechazar(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unPedidoYaResueltoNoCambiaDeEstado() {
        var confirmado = Pedido.nuevo(CLARA, List.of(item("p1", 1, "10.00")), AHORA).confirmar();

        assertThatThrownBy(() -> confirmado.rechazar("tarde"))
                .isInstanceOf(TransicionInvalidaException.class)
                .hasMessageContaining("está CONFIRMADO");
        assertThatThrownBy(confirmado::confirmar).isInstanceOf(TransicionInvalidaException.class);
    }

    @Test
    void seCancelaPendienteOConfirmadoPeroNoRechazado() {
        var pendiente = Pedido.nuevo(CLARA, List.of(item("p1", 1, "10.00")), AHORA);

        assertThat(pendiente.cancelar().estado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(pendiente.confirmar().cancelar().estado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThatThrownBy(() -> pendiente.rechazar("sin stock").cancelar())
                .isInstanceOf(TransicionInvalidaException.class);
        assertThatThrownBy(() -> pendiente.cancelar().cancelar())
                .isInstanceOf(TransicionInvalidaException.class);
    }
}
