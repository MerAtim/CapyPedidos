package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import com.meratim.capypedidos.catalogo.dominio.Producto;
import java.math.BigDecimal;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Cómo se guarda un producto en MongoDB. Separado del dominio a propósito. */
@Document("productos")
record ProductoDocumento(@Id String id, String nombre, String descripcion, BigDecimal precio, int stock,
        Boolean activo) {

    static ProductoDocumento desde(Producto producto) {
        return new ProductoDocumento(producto.id(), producto.nombre(), producto.descripcion(), producto.precio(),
                producto.stock(), producto.activo());
    }

    /** Los productos guardados antes de que existiera la baja no tienen el campo: están activos. */
    Producto aDominio() {
        return new Producto(id, nombre, descripcion, precio, stock, !Boolean.FALSE.equals(activo));
    }
}
