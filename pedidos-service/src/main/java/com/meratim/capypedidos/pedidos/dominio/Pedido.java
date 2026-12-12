package com.meratim.capypedidos.pedidos.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * Un pedido de la tienda. Nace en estado {@link EstadoPedido#PENDIENTE}: en las
 * próximas fases el catálogo confirma o rechaza la reserva de stock.
 */
public record Pedido(UUID id, EstadoPedido estado, Instant creadoEn, List<ItemPedido> items) {

    public Pedido {
        if (id == null || estado == null || creadoEn == null) {
            throw new IllegalArgumentException("El pedido necesita id, estado y fecha de creación");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe tener al menos un ítem");
        }
        var productos = new HashSet<String>();
        for (var item : items) {
            if (!productos.add(item.productoId())) {
                throw new IllegalArgumentException("El producto " + item.productoId() + " está repetido en el pedido");
            }
        }
        items = List.copyOf(items);
    }

    public BigDecimal total() {
        return items.stream().map(ItemPedido::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static Pedido nuevo(List<ItemPedido> items, Instant ahora) {
        return new Pedido(UUID.randomUUID(), EstadoPedido.PENDIENTE, ahora, items);
    }
}
