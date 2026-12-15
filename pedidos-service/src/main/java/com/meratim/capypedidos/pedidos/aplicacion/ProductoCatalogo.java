package com.meratim.capypedidos.pedidos.aplicacion;

import java.math.BigDecimal;

/**
 * Lo que pedidos necesita saber de un producto del catálogo.
 *
 * @param disponible {@code false} si el catálogo lo dio de baja: ya no se vende
 */
public record ProductoCatalogo(String id, String nombre, BigDecimal precio, int stock, boolean disponible) {

    /** Un producto que se vende. */
    public ProductoCatalogo(String id, String nombre, BigDecimal precio, int stock) {
        this(id, nombre, precio, stock, true);
    }
}
