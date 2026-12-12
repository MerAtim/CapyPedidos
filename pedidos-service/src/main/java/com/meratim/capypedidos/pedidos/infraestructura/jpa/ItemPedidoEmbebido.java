package com.meratim.capypedidos.pedidos.infraestructura.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

@Embeddable
record ItemPedidoEmbebido(
        @Column(name = "producto_id", nullable = false, length = 64) String productoId,
        @Column(nullable = false) int cantidad,
        @Column(name = "precio_unitario", nullable = false, precision = 12, scale = 2) BigDecimal precioUnitario) {
}
