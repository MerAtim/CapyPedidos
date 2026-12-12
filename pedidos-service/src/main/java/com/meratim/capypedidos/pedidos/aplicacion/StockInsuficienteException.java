package com.meratim.capypedidos.pedidos.aplicacion;

public class StockInsuficienteException extends RuntimeException {

    public StockInsuficienteException(String productoId, int pedido, int disponible) {
        super("No hay stock suficiente de " + productoId + ": se pidieron " + pedido + " y hay " + disponible);
    }
}
