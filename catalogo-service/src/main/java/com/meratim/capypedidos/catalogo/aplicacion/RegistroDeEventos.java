package com.meratim.capypedidos.catalogo.aplicacion;

import com.meratim.capypedidos.catalogo.aplicacion.eventos.EventoDeCatalogo;

/**
 * Puerto para avisar al resto del sistema. Se llama dentro de la misma transacción que
 * guarda la reserva: si la transacción se deshace, el evento tampoco sale.
 */
public interface RegistroDeEventos {

    void registrar(EventoDeCatalogo evento);
}
