package com.meratim.capypedidos.pedidos.aplicacion.eventos;

import java.time.Instant;
import java.util.UUID;

/** El cliente canceló el pedido: si había stock reservado, el catálogo lo tiene que devolver. */
public record PedidoCancelado(UUID pedidoId, Instant ocurridoEn) implements EventoDePedido {
}
