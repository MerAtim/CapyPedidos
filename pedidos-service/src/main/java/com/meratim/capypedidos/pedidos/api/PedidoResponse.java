package com.meratim.capypedidos.pedidos.api;

import com.meratim.capypedidos.pedidos.dominio.EstadoPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record PedidoResponse(UUID id, EstadoPedido estado, Instant creadoEn, List<Item> items) {

    record Item(String productoId, int cantidad) {
    }

    static PedidoResponse desde(Pedido pedido) {
        return new PedidoResponse(pedido.id(), pedido.estado(), pedido.creadoEn(),
                pedido.items().stream().map(i -> new Item(i.productoId(), i.cantidad())).toList());
    }
}
