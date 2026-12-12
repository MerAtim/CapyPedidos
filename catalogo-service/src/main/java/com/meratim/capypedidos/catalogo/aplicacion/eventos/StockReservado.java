package com.meratim.capypedidos.catalogo.aplicacion.eventos;

import java.time.Instant;
import java.util.UUID;

/** El stock de todo el pedido quedó apartado: el pedido se puede confirmar. */
public record StockReservado(UUID pedidoId, Instant ocurridoEn) implements EventoDeCatalogo {
}
