package com.meratim.capypedidos.pedidos.dominio;

import java.util.UUID;

public class PedidoNoEncontradoException extends RuntimeException {

    public PedidoNoEncontradoException(UUID id) {
        super("No existe el pedido " + id);
    }
}
