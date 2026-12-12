package com.meratim.capypedidos.catalogo.aplicacion.eventos;

import java.time.Instant;
import java.util.UUID;

/** No se pudo reservar el pedido completo, así que no se reservó nada. */
public record StockRechazado(UUID pedidoId, String motivo, Instant ocurridoEn) implements EventoDeCatalogo {
}
