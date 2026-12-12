package com.meratim.capypedidos.pedidos.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.meratim.capypedidos.pedidos.aplicacion.eventos.EventoDePedido;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoCreado;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import com.meratim.capypedidos.pedidos.dominio.PedidoRepositorio;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

/** El caso de uso con dobles en memoria: sin Spring, sin red y sin base de datos. */
class PedidoServiceTest {

    private final CatalogoEnMemoria catalogo = new CatalogoEnMemoria();
    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final List<EventoDePedido> eventos = new ArrayList<>();
    private final PedidoService servicio = new PedidoService(repositorio, catalogo, eventos::add,
            TransactionOperations.withoutTransaction(),
            Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void creaElPedidoConLosPreciosDelCatalogo() {
        catalogo.agregar("yerba", "4500.50", 10);
        catalogo.agregar("azucar", "1200.00", 3);

        var pedido = servicio.crear(List.of(new LineaSolicitada("yerba", 2), new LineaSolicitada("azucar", 1)));

        assertThat(pedido.total()).isEqualByComparingTo("10201.00");
        assertThat(pedido.items()).extracting("precioUnitario")
                .containsExactly(new BigDecimal("4500.50"), new BigDecimal("1200.00"));
        assertThat(repositorio.pedidos).containsKey(pedido.id());
        assertThat(catalogo.consultas).isEqualTo(1);
    }

    @Test
    void avisaQueSeCreoElPedidoConSusItems() {
        catalogo.agregar("yerba", "4500.50", 10);

        var pedido = servicio.crear(List.of(new LineaSolicitada("yerba", 2)));

        assertThat(eventos).singleElement().isInstanceOfSatisfying(PedidoCreado.class, evento -> {
            assertThat(evento.pedidoId()).isEqualTo(pedido.id());
            assertThat(evento.items()).containsExactly(new PedidoCreado.Item("yerba", 2));
        });
    }

    @Test
    void rechazaProductosQueNoExistenYLosNombraTodos() {
        catalogo.agregar("yerba", "4500.50", 10);

        assertThatThrownBy(() -> servicio.crear(List.of(
                new LineaSolicitada("yerba", 1), new LineaSolicitada("mate", 1), new LineaSolicitada("bombilla", 1))))
                .isInstanceOf(ProductosInexistentesException.class)
                .hasMessageContaining("bombilla, mate");
        assertThat(repositorio.pedidos).isEmpty();
    }

    @Test
    void rechazaSiNoAlcanzaElStock() {
        catalogo.agregar("yerba", "4500.50", 1);

        assertThatThrownBy(() -> servicio.crear(List.of(new LineaSolicitada("yerba", 2))))
                .isInstanceOf(StockInsuficienteException.class)
                .hasMessageContaining("se pidieron 2 y hay 1");
        assertThat(repositorio.pedidos).isEmpty();
        assertThat(eventos).isEmpty();
    }

    @Test
    void siElCatalogoNoRespondeNoGuardaNada() {
        catalogo.caido = true;

        assertThatThrownBy(() -> servicio.crear(List.of(new LineaSolicitada("yerba", 1))))
                .isInstanceOf(CatalogoNoDisponibleException.class);
        assertThat(repositorio.pedidos).isEmpty();
    }

    @Test
    void rechazaUnPedidoVacioSinConsultarAlCatalogo() {
        assertThatThrownBy(() -> servicio.crear(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(catalogo.consultas).isZero();
    }

    private static class CatalogoEnMemoria implements Catalogo {
        private final Map<String, ProductoCatalogo> productos = new HashMap<>();
        private int consultas;
        private boolean caido;

        void agregar(String id, String precio, int stock) {
            productos.put(id, new ProductoCatalogo(id, id, new BigDecimal(precio), stock));
        }

        @Override
        public List<ProductoCatalogo> buscar(Collection<String> ids) {
            consultas++;
            if (caido) {
                throw new CatalogoNoDisponibleException(new RuntimeException("sin conexión"));
            }
            return ids.stream().map(productos::get).filter(p -> p != null).toList();
        }
    }

    private static class RepositorioEnMemoria implements PedidoRepositorio {
        private final Map<UUID, Pedido> pedidos = new HashMap<>();

        @Override
        public Pedido guardar(Pedido pedido) {
            pedidos.put(pedido.id(), pedido);
            return pedido;
        }

        @Override
        public Optional<Pedido> buscarPorId(UUID id) {
            return Optional.ofNullable(pedidos.get(id));
        }

        @Override
        public List<Pedido> listar() {
            return new ArrayList<>(pedidos.values());
        }
    }
}
