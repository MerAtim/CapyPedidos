package com.meratim.capypedidos.pedidos.aplicacion.eventos;

import com.meratim.capypedidos.pedidos.dominio.Pedido;
import java.time.Instant;
import java.util.UUID;

/** El catálogo no pudo reservar el stock y el pedido quedó rechazado. */
public record PedidoRechazado(UUID pedidoId, String motivo, Instant ocurridoEn) implements EventoDePedido {

    public static PedidoRechazado de(Pedido pedido, Instant cuando) {
        return new PedidoRechazado(pedido.id(), pedido.motivoRechazo(), cuando);
    }
}
