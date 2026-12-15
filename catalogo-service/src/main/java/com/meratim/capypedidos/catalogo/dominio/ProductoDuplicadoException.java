package com.meratim.capypedidos.catalogo.dominio;

import java.util.Optional;

/** Ya hay un producto con ese nombre: para sumar unidades se repone su stock, no se crea otro. */
public class ProductoDuplicadoException extends RuntimeException {

    private final String idExistente;

    /** Cuando se sabe cuál es el producto que ya existe. */
    public ProductoDuplicadoException(Producto existente) {
        this(existente.nombre(), existente.id());
    }

    /** Cuando lo frenó el índice único y no se sabe cuál es el otro. */
    public ProductoDuplicadoException(String nombre) {
        this(nombre, null);
    }

    private ProductoDuplicadoException(String nombre, String idExistente) {
        super("Ya hay un producto llamado " + nombre + " en el catálogo. Para sumar unidades, reponé su stock.");
        this.idExistente = idExistente;
    }

    public Optional<String> idExistente() {
        return Optional.ofNullable(idExistente);
    }
}
