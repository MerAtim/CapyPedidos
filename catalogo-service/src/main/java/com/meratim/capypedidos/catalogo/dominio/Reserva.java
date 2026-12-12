package com.meratim.capypedidos.catalogo.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Lo que el catálogo resolvió para un pedido. Hay como mucho una por pedido: es lo que
 * impide reservar dos veces el stock si el mismo evento llega repetido.
 *
 * @param motivo por qué se rechazó; {@code null} si se reservó
 */
public record Reserva(UUID pedidoId, List<Linea> lineas, Estado estado, String motivo, Instant creadaEn) {

    public enum Estado { RESERVADA, RECHAZADA, DEVUELTA }

    public record Linea(String productoId, int cantidad) {

        public Linea {
            if (productoId == null || productoId.isBlank()) {
                throw new IllegalArgumentException("Falta el producto de la línea");
            }
            if (cantidad <= 0) {
                throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
            }
        }
    }

    public Reserva {
        Objects.requireNonNull(pedidoId, "pedidoId");
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(creadaEn, "creadaEn");
        lineas = List.copyOf(lineas);
        if (lineas.isEmpty()) {
            throw new IllegalArgumentException("Una reserva necesita al menos una línea");
        }
        if (estado == Estado.RECHAZADA && (motivo == null || motivo.isBlank())) {
            throw new IllegalArgumentException("Un rechazo tiene que explicar el motivo");
        }
    }

    /** Solo hay algo que devolver si el stock se llegó a reservar. */
    public boolean tieneStockApartado() {
        return estado == Estado.RESERVADA;
    }

    /** El pedido se canceló y el stock volvió al catálogo. */
    public Reserva devuelta() {
        if (!tieneStockApartado()) {
            throw new IllegalStateException("La reserva del pedido " + pedidoId + " está " + estado);
        }
        return new Reserva(pedidoId, lineas, Estado.DEVUELTA, null, creadaEn);
    }

    public static Reserva reservada(UUID pedidoId, List<Linea> lineas, Instant cuando) {
        return new Reserva(pedidoId, lineas, Estado.RESERVADA, null, cuando);
    }

    public static Reserva rechazada(UUID pedidoId, List<Linea> lineas, String motivo, Instant cuando) {
        return new Reserva(pedidoId, lineas, Estado.RECHAZADA, motivo, cuando);
    }
}
