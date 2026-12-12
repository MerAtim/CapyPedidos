package com.meratim.capypedidos.pedidos.aplicacion;

import com.meratim.capypedidos.pedidos.aplicacion.eventos.EventoDePedido;

/**
 * Puerto para avisar al resto del sistema. Se llama dentro de la misma transacción que guarda
 * el pedido: si la transacción se deshace, el evento tampoco sale.
 */
public interface RegistroDeEventos {

    void registrar(EventoDePedido evento);
}
