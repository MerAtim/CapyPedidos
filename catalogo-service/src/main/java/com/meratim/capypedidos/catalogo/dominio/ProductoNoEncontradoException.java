package com.meratim.capypedidos.catalogo.dominio;

public class ProductoNoEncontradoException extends RuntimeException {

    public ProductoNoEncontradoException(String id) {
        super("No existe el producto " + id);
    }
}
