package com.meratim.capypedidos.pedidos.aplicacion;

import java.util.Collection;
import java.util.List;

/**
 * Puerto hacia el servicio de catálogo. El caso de uso no sabe si la respuesta llega por
 * HTTP, por mensajería o de un doble de prueba.
 */
public interface Catalogo {

    /**
     * Devuelve los productos que existen; los ids que no existen no aparecen.
     *
     * @throws CatalogoNoDisponibleException si el catálogo no responde
     */
    List<ProductoCatalogo> buscar(Collection<String> ids);
}
