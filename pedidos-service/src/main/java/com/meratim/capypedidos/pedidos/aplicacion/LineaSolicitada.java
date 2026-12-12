package com.meratim.capypedidos.pedidos.aplicacion;

/** Lo que pide el cliente: qué producto y cuántos. El precio lo pone el catálogo. */
public record LineaSolicitada(String productoId, int cantidad) {
}
