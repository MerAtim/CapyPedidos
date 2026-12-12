package com.meratim.capypedidos.pedidos.aplicacion;

public class CatalogoNoDisponibleException extends RuntimeException {

    public CatalogoNoDisponibleException(Throwable causa) {
        super("El catálogo no está disponible en este momento", causa);
    }
}
