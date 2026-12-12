package com.meratim.capypedidos.catalogo.dominio;

import java.util.List;
import java.util.Optional;

/** Puerto de salida: el dominio no sabe que los productos viven en MongoDB. */
public interface ProductoRepositorio {

    Producto guardar(Producto producto);

    Optional<Producto> buscarPorId(String id);

    List<Producto> listar();
}
