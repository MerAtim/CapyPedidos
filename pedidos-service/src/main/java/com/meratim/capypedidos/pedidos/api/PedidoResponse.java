package com.meratim.capypedidos.pedidos.api;

import com.meratim.capypedidos.pedidos.dominio.EstadoPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record PedidoResponse(UUID id, EstadoPedido estado,
        @Schema(description = "Solo si el pedido fue rechazado",
                example = "Stock insuficiente de Yerba: se pidieron 3 y hay 1")
        String motivoRechazo,
        Instant creadoEn,
        @Schema(description = "Suma de los subtotales, con el precio del momento del pedido", example = "9001.00")
        BigDecimal total,
        List<Item> items) {

    record Item(String productoId, int cantidad, BigDecimal precioUnitario, BigDecimal subtotal) {
    }

    static PedidoResponse desde(Pedido pedido) {
        return new PedidoResponse(pedido.id(), pedido.estado(), pedido.motivoRechazo(), pedido.creadoEn(),
                pedido.total(),
                pedido.items().stream()
                        .map(i -> new Item(i.productoId(), i.cantidad(), i.precioUnitario(), i.subtotal()))
                        .toList());
    }
}
