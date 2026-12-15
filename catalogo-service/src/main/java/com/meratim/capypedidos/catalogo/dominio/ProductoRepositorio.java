package com.meratim.capypedidos.catalogo.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Puerto de salida: el dominio no sabe que los productos viven en MongoDB. */
public interface ProductoRepositorio {

    Producto guardar(Producto producto);

    Optional<Producto> buscarPorId(String id);

    List<Producto> listar();

    /** Devuelve los que existen; los ids que no existen simplemente no aparecen. */
    List<Producto> buscarPorIds(Collection<String> ids);

    /**
     * Resta stock solo si alcanza, en una sola operación atómica: nunca deja stock negativo,
     * aunque dos pedidos compitan por el mismo producto.
     *
     * @return {@code false} si no había stock suficiente o el producto no existe
     */
    boolean descontarStock(String id, int cantidad);

    /** @return {@code false} si el producto ya no existe */
    boolean devolverStock(String id, int cantidad);

    /**
     * Suma unidades al stock en una sola operación atómica, sin pisar lo que reservan los pedidos
     * mientras tanto.
     *
     * @return el producto con el stock nuevo, o vacío si no existe
     */
    Optional<Producto> reponerStock(String id, int cantidad);

    /** Compara sin distinguir mayúsculas ni acentos: "Café" y "cafe" son el mismo nombre. */
    Optional<Producto> buscarPorNombre(String nombre);
}
