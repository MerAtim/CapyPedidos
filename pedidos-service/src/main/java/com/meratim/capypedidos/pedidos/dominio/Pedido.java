package com.meratim.capypedidos.pedidos.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * Un pedido de la tienda. Nace en estado {@link EstadoPedido#PENDIENTE} y queda así hasta
 * que el catálogo responde si pudo reservar el stock.
 *
 * @param clienteId quién hizo el pedido: el {@code sub} de su token, el id del usuario en Keycloak
 * @param motivoRechazo por qué se rechazó; {@code null} si no está rechazado
 */
public record Pedido(UUID id, String clienteId, EstadoPedido estado, Instant creadoEn, List<ItemPedido> items,
        String motivoRechazo) {

    public Pedido {
        if (id == null || estado == null || creadoEn == null) {
            throw new IllegalArgumentException("El pedido necesita id, estado y fecha de creación");
        }
        if (clienteId == null || clienteId.isBlank()) {
            throw new IllegalArgumentException("El pedido necesita saber de qué cliente es");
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
        if (estado == EstadoPedido.RECHAZADO && (motivoRechazo == null || motivoRechazo.isBlank())) {
            throw new IllegalArgumentException("Un pedido rechazado tiene que decir por qué");
        }
        items = List.copyOf(items);
    }

    public BigDecimal total() {
        return items.stream().map(ItemPedido::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean esDe(String cliente) {
        return clienteId.equals(cliente);
    }

    public boolean estaPendiente() {
        return estado == EstadoPedido.PENDIENTE;
    }

    /** El catálogo reservó el stock. */
    public Pedido confirmar() {
        exigirPendiente("confirmar");
        return new Pedido(id, clienteId, EstadoPedido.CONFIRMADO, creadoEn, items, null);
    }

    /** El catálogo no pudo reservar el stock. */
    public Pedido rechazar(String motivo) {
        exigirPendiente("rechazar");
        return new Pedido(id, clienteId, EstadoPedido.RECHAZADO, creadoEn, items, motivo);
    }

    /**
     * El cliente se arrepiente. Se puede cancelar mientras está pendiente o ya confirmado; si el
     * catálogo había reservado stock, lo devuelve al enterarse.
     */
    public Pedido cancelar() {
        if (estado != EstadoPedido.PENDIENTE && estado != EstadoPedido.CONFIRMADO) {
            throw new TransicionInvalidaException(id, estado, "cancelar");
        }
        return new Pedido(id, clienteId, EstadoPedido.CANCELADO, creadoEn, items, null);
    }

    private void exigirPendiente(String accion) {
        if (!estaPendiente()) {
            throw new TransicionInvalidaException(id, estado, accion);
        }
    }

    public static Pedido nuevo(String clienteId, List<ItemPedido> items, Instant ahora) {
        return new Pedido(UUID.randomUUID(), clienteId, EstadoPedido.PENDIENTE, ahora, items, null);
    }
}
