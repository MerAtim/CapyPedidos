package com.meratim.capypedidos.pedidos.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: el dominio no sabe que los pedidos viven en PostgreSQL. */
public interface PedidoRepositorio {

    Pedido guardar(Pedido pedido);

    /** Guarda el nuevo estado de un pedido que ya existe. */
    Pedido actualizar(Pedido pedido);

    Optional<Pedido> buscarPorId(UUID id);

    List<Pedido> listar();

    List<Pedido> listarDe(String clienteId);
}
