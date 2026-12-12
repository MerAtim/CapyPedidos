package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.UUID;

/**
 * Lo que el catálogo necesita del evento {@code PedidoCreado}. No comparte clases con
 * pedidos: lee solo los campos que usa e ignora el resto, así pedidos puede agregar campos
 * sin romper al catálogo.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record PedidoCreadoMensaje(UUID pedidoId, List<Item> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(String productoId, int cantidad) {
    }
}
