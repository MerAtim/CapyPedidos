package com.meratim.capypedidos.pedidos.dominio;

import java.math.BigDecimal;

/**
 * Una línea del pedido. Guarda el precio que tenía el producto al momento de pedirlo:
 * si después el catálogo cambia el precio, el pedido no cambia.
 */
public record ItemPedido(String productoId, int cantidad, BigDecimal precioUnitario) {

    public ItemPedido {
        if (productoId == null || productoId.isBlank()) {
            throw new IllegalArgumentException("Cada ítem necesita el id del producto");
        }
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
        }
        if (precioUnitario == null || precioUnitario.signum() <= 0) {
            throw new IllegalArgumentException("El precio unitario debe ser mayor que cero");
        }
    }

    public BigDecimal subtotal() {
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad));
    }
}
