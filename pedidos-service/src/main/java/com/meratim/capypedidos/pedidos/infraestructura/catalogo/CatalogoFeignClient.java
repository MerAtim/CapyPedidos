package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Cliente HTTP declarativo del catálogo. El nombre es el que el catálogo registra en Eureka:
 * Feign le pide una instancia al balanceador de carga, sin direcciones fijas.
 */
@FeignClient(name = "catalogo-service", path = "/api/productos")
interface CatalogoFeignClient {

    @GetMapping
    List<ProductoDto> buscarPorIds(@RequestParam("ids") Collection<String> ids);

    /** {@code activo} es {@code null} si el catálogo todavía no lo informa: se toma como activo. */
    record ProductoDto(String id, String nombre, BigDecimal precio, int stock, Boolean activo) {
    }
}
