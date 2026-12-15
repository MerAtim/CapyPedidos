package com.meratim.capypedidos.catalogo.dominio;

import java.math.BigDecimal;

/**
 * Un producto del catálogo. Valida sus propias reglas al construirse, así que
 * no puede existir un producto con precio, stock o nombre inválidos.
 *
 * @param id el identificador; es {@code null} hasta que el producto se guarda
 */
public record Producto(String id, String nombre, String descripcion, BigDecimal precio, int stock) {

    public Producto {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del producto es obligatorio");
        }
        if (precio == null || precio.signum() <= 0) {
            throw new IllegalArgumentException("El precio debe ser mayor que cero");
        }
        if (precio.scale() > 2) {
            throw new IllegalArgumentException("El precio no puede tener más de dos decimales");
        }
        if (stock < 0) {
            throw new IllegalArgumentException("El stock no puede ser negativo");
        }
        // Sin espacios de más: "Yerba  mate " y "Yerba mate" son el mismo nombre.
        nombre = nombre.strip().replaceAll("\\s+", " ");
    }

    public static Producto nuevo(String nombre, String descripcion, BigDecimal precio, int stock) {
        return new Producto(null, nombre, descripcion, precio, stock);
    }
}
