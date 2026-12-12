package com.meratim.capypedidos.pedidos.aplicacion;

import java.util.SortedSet;

public class ProductosInexistentesException extends RuntimeException {

    public ProductosInexistentesException(SortedSet<String> ids) {
        super("Estos productos no existen en el catálogo: " + String.join(", ", ids));
    }
}
