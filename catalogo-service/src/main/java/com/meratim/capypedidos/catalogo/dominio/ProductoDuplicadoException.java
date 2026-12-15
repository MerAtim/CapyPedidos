package com.meratim.capypedidos.catalogo.dominio;

import java.util.Optional;

/**
 * Ya hay un producto con ese nombre: para sumar unidades se repone su stock, y si estaba dado de
 * baja se reactiva. No se crea otro.
 */
public class ProductoDuplicadoException extends RuntimeException {

    private final Producto existente;

    /** Cuando se sabe cuál es el producto que ya existe. */
    public ProductoDuplicadoException(Producto existente) {
        super(mensaje(existente.nombre(), existente.activo()));
        this.existente = existente;
    }

    /** Cuando lo frenó el índice único y no se sabe cuál es el otro. */
    public ProductoDuplicadoException(String nombre) {
        super(mensaje(nombre, true));
        this.existente = null;
    }

    private static String mensaje(String nombre, boolean activo) {
        return activo
                ? "Ya hay un producto llamado " + nombre + " en el catálogo. Para sumar unidades, reponé su stock."
                : "Ya hay un producto llamado " + nombre + ", dado de baja. Reactivalo en lugar de crear otro.";
    }

    public Optional<Producto> existente() {
        return Optional.ofNullable(existente);
    }
}
