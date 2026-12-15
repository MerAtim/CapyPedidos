package com.meratim.capypedidos.catalogo.api;

import com.meratim.capypedidos.catalogo.dominio.Producto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

record ProductoResponse(
        @Schema(example = "6b1cea1842aca02ffea3c804") String id,
        @Schema(example = "Yerba mate") String nombre,
        @Schema(example = "1 kg, con palo") String descripcion,
        @Schema(example = "4500.50") BigDecimal precio,
        @Schema(description = "Unidades disponibles; lo reservado por pedidos ya está descontado",
                example = "12") int stock,
        @Schema(description = "false si se dio de baja: ya no se vende, pero los pedidos viejos lo encuentran",
                example = "true") boolean activo) {

    static ProductoResponse desde(Producto producto) {
        return new ProductoResponse(producto.id(), producto.nombre(), producto.descripcion(), producto.precio(),
                producto.stock(), producto.activo());
    }
}
