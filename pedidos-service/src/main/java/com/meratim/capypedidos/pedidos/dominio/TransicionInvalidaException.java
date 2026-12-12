package com.meratim.capypedidos.pedidos.dominio;

import java.util.UUID;

/** Se intentó llevar un pedido a un estado al que no puede pasar desde el actual. */
public class TransicionInvalidaException extends RuntimeException {

    public TransicionInvalidaException(UUID id, EstadoPedido estado, String accion) {
        super("No se puede %s el pedido %s porque está %s".formatted(accion, id, estado));
    }
}
