package com.meratim.capypedidos.pedidos.aplicacion;

import java.util.SortedSet;

/** El pedido incluye productos que el catálogo dio de baja. */
public class ProductosNoDisponiblesException extends RuntimeException {

    public ProductosNoDisponiblesException(SortedSet<String> nombres) {
        super("Estos productos ya no se venden: " + String.join(", ", nombres));
    }
}
