package com.meratim.capypedidos.catalogo.dominio;

import java.math.BigDecimal;

/**
 * Un producto del catálogo. Valida sus propias reglas al construirse, así que
 * no puede existir un producto con precio, stock o nombre inválidos.
 *
 * <p>Un producto no se borra: se da de baja. Deja de venderse, pero los pedidos que ya lo
 * compraron lo siguen encontrando.
 *
 * @param id el identificador; es {@code null} hasta que el producto se guarda
 * @param activo {@code false} si se dio de baja
 */
public record Producto(String id, String nombre, String descripcion, BigDecimal precio, int stock,
        boolean activo) {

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
        return new Producto(null, nombre, descripcion, precio, stock, true);
    }

    /** Cambia lo que ve el cliente. El stock no se edita: cambia con reposiciones y pedidos. */
    public Producto editar(String nombre, String descripcion, BigDecimal precio) {
        return new Producto(id, nombre, descripcion, precio, stock, activo);
    }

    public Producto darDeBaja() {
        return new Producto(id, nombre, descripcion, precio, stock, false);
    }

    public Producto reactivar() {
        return new Producto(id, nombre, descripcion, precio, stock, true);
    }

    public Producto conStock(int stock) {
        return new Producto(id, nombre, descripcion, precio, stock, activo);
    }
}
