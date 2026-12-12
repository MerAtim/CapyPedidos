package com.meratim.capypedidos.pedidos.api;

import com.meratim.capypedidos.pedidos.dominio.EstadoPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record PedidoResponse(UUID id, EstadoPedido estado, String motivoRechazo, Instant creadoEn, BigDecimal total,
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
