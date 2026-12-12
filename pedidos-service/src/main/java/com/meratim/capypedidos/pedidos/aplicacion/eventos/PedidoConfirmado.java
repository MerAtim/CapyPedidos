package com.meratim.capypedidos.pedidos.aplicacion.eventos;

import com.meratim.capypedidos.pedidos.dominio.Pedido;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** El stock quedó reservado y el pedido está confirmado. */
public record PedidoConfirmado(UUID pedidoId, BigDecimal total, Instant ocurridoEn) implements EventoDePedido {

    public static PedidoConfirmado de(Pedido pedido, Instant cuando) {
        return new PedidoConfirmado(pedido.id(), pedido.total(), cuando);
    }
}
