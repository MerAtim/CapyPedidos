package com.meratim.capypedidos.pedidos.aplicacion.eventos;

import com.meratim.capypedidos.pedidos.dominio.Pedido;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Se creó un pedido y espera que el catálogo reserve el stock. */
public record PedidoCreado(UUID pedidoId, List<Item> items, Instant ocurridoEn) implements EventoDePedido {

    public record Item(String productoId, int cantidad) {
    }

    public static PedidoCreado de(Pedido pedido) {
        return new PedidoCreado(pedido.id(),
                pedido.items().stream().map(i -> new Item(i.productoId(), i.cantidad())).toList(),
                pedido.creadoEn());
    }
}
