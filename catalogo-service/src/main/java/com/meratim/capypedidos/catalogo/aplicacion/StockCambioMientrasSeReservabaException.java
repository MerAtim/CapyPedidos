package com.meratim.capypedidos.catalogo.aplicacion;

/**
 * Otro pedido se llevó el stock entre la lectura y el descuento. Deshace la transacción;
 * el mensaje se reintenta y en la próxima vuelta se decide con el stock nuevo.
 */
public class StockCambioMientrasSeReservabaException extends RuntimeException {

    public StockCambioMientrasSeReservabaException(String productoId) {
        super("El stock del producto " + productoId + " cambió mientras se reservaba");
    }
}
