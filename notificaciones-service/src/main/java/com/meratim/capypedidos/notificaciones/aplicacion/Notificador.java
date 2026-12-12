package com.meratim.capypedidos.notificaciones.aplicacion;

/** Puerto de salida: por dónde le llega el aviso al cliente (mail, SMS, push...). */
public interface Notificador {

    void enviar(Notificacion notificacion);
}
