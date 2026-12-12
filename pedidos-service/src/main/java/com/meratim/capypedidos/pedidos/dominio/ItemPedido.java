package com.meratim.capypedidos.pedidos.dominio;

public record ItemPedido(String productoId, int cantidad) {

    public ItemPedido {
        if (productoId == null || productoId.isBlank()) {
            throw new IllegalArgumentException("Cada ítem necesita el id del producto");
        }
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
        }
    }
}
