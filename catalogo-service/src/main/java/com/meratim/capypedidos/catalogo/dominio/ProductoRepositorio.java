package com.meratim.capypedidos.catalogo.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Puerto de salida: el dominio no sabe que los productos viven en MongoDB. */
public interface ProductoRepositorio {

    Producto guardar(Producto producto);

    Optional<Producto> buscarPorId(String id);

    /** Los que se venden: lo que ve cualquiera en el catálogo. */
    List<Producto> listarActivos();

    List<Producto> listarDadosDeBaja();

    /**
     * Guarda los datos que cambia un administrador (nombre, descripción, precio y si está activo)
     * sin tocar el stock: así no pisa lo que reservan los pedidos mientras tanto.
     *
     * @return el producto actualizado, o vacío si no existe
     * @throws ProductoDuplicadoException si el nombre nuevo es el de otro producto
     */
    Optional<Producto> actualizarSinTocarStock(Producto producto);

    /** Devuelve los que existen; los ids que no existen simplemente no aparecen. */
    List<Producto> buscarPorIds(Collection<String> ids);

    /**
     * Resta stock solo si alcanza y el producto sigue activo, en una sola operación atómica: nunca
     * deja stock negativo, aunque dos pedidos compitan por el mismo producto.
     *
     * @return {@code false} si no había stock suficiente, se dio de baja o no existe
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
