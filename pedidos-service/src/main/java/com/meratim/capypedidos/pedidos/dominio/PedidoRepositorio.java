package com.meratim.capypedidos.pedidos.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: el dominio no sabe que los pedidos viven en PostgreSQL. */
public interface PedidoRepositorio {

    Pedido guardar(Pedido pedido);

    Optional<Pedido> buscarPorId(UUID id);

    List<Pedido> listar();
}
