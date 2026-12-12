package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import com.meratim.capypedidos.pedidos.aplicacion.Catalogo;
import com.meratim.capypedidos.pedidos.aplicacion.CatalogoNoDisponibleException;
import com.meratim.capypedidos.pedidos.aplicacion.ProductoCatalogo;
import feign.FeignException;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;

/** Adaptador: implementa el puerto {@link Catalogo} llamando al servicio por HTTP con Feign. */
@Component
class CatalogoHttp implements Catalogo {

    private final CatalogoFeignClient cliente;

    CatalogoHttp(CatalogoFeignClient cliente) {
        this.cliente = cliente;
    }

    @Override
    public List<ProductoCatalogo> buscar(Collection<String> ids) {
        try {
            return cliente.buscarPorIds(ids).stream()
                    .map(p -> new ProductoCatalogo(p.id(), p.nombre(), p.precio(), p.stock()))
                    .toList();
        } catch (FeignException e) {
            throw new CatalogoNoDisponibleException(e);
        }
    }
}
