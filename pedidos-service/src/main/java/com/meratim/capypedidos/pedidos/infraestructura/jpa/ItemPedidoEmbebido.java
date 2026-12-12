package com.meratim.capypedidos.pedidos.infraestructura.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
record ItemPedidoEmbebido(
        @Column(name = "producto_id", nullable = false, length = 64) String productoId,
        @Column(nullable = false) int cantidad) {
}
