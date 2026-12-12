package com.meratim.capypedidos.catalogo.api;

import com.meratim.capypedidos.catalogo.dominio.Producto;
import java.math.BigDecimal;

record ProductoResponse(String id, String nombre, String descripcion, BigDecimal precio, int stock) {

    static ProductoResponse desde(Producto producto) {
        return new ProductoResponse(
                producto.id(), producto.nombre(), producto.descripcion(), producto.precio(), producto.stock());
    }
}
