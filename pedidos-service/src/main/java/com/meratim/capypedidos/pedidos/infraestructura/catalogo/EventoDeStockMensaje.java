package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;

/**
 * Lo que pedidos necesita de StockReservado y StockRechazado. No comparte clases con el
 * catálogo: lee solo los campos que usa e ignora el resto.
 *
 * @param motivo solo viene en StockRechazado
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record EventoDeStockMensaje(UUID pedidoId, String motivo) {
}
