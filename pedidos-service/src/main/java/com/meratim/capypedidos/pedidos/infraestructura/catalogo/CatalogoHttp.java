package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import com.meratim.capypedidos.pedidos.aplicacion.Catalogo;
import com.meratim.capypedidos.pedidos.aplicacion.CatalogoNoDisponibleException;
import com.meratim.capypedidos.pedidos.aplicacion.ProductoCatalogo;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Adaptador: implementa el puerto {@link Catalogo} llamando al servicio por HTTP con Feign.
 *
 * <p>La llamada va protegida con Resilience4j. El reintento envuelve al circuit breaker, así
 * cada intento cuenta en la ventana del breaker; con el circuito abierto no se llama al
 * catálogo ni se reintenta, y el pedido falla enseguida con 503. Reintentar es seguro porque
 * la consulta es un GET sin efectos. La configuración está en {@code application.yml}.
 */
@Component
class CatalogoHttp implements Catalogo {

    static final String NOMBRE = "catalogo";

    private final CatalogoFeignClient cliente;
    private final CircuitBreaker circuitBreaker;
    private final Retry reintento;

    CatalogoHttp(CatalogoFeignClient cliente, CircuitBreakerRegistry circuitBreakers, RetryRegistry reintentos) {
        this.cliente = cliente;
        this.circuitBreaker = circuitBreakers.circuitBreaker(NOMBRE);
        this.reintento = reintentos.retry(NOMBRE);
    }

    @Override
    public List<ProductoCatalogo> buscar(Collection<String> ids) {
        Supplier<List<CatalogoFeignClient.ProductoDto>> llamada = () -> cliente.buscarPorIds(ids);
        var protegida = Retry.decorateSupplier(reintento, CircuitBreaker.decorateSupplier(circuitBreaker, llamada));
        try {
            return protegida.get().stream()
                    .map(p -> new ProductoCatalogo(p.id(), p.nombre(), p.precio(), p.stock(),
                            !Boolean.FALSE.equals(p.activo())))
                    .toList();
        } catch (FeignException | CallNotPermittedException e) {
            throw new CatalogoNoDisponibleException(e);
        }
    }
}
