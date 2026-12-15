package com.meratim.capypedidos.pedidos.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.meratim.capypedidos.pedidos.aplicacion.eventos.EventoDePedido;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoCancelado;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoConfirmado;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoCreado;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoRechazado;
import com.meratim.capypedidos.pedidos.dominio.EstadoPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import com.meratim.capypedidos.pedidos.dominio.PedidoNoEncontradoException;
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

    private static final Solicitante CLARA = Solicitante.cliente("id-de-clara");
    private static final Solicitante OTRO = Solicitante.cliente("id-de-otro");
    private static final Solicitante ADMIN = Solicitante.administrador("id-del-admin");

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

        var pedido = servicio.crear(CLARA, List.of(new LineaSolicitada("yerba", 2), new LineaSolicitada("azucar", 1)));

        assertThat(pedido.total()).isEqualByComparingTo("10201.00");
        assertThat(pedido.items()).extracting("precioUnitario")
                .containsExactly(new BigDecimal("4500.50"), new BigDecimal("1200.00"));
        assertThat(repositorio.pedidos).containsKey(pedido.id());
        assertThat(catalogo.consultas).isEqualTo(1);
    }

    @Test
    void avisaQueSeCreoElPedidoConSusItems() {
        catalogo.agregar("yerba", "4500.50", 10);

        var pedido = servicio.crear(CLARA, List.of(new LineaSolicitada("yerba", 2)));

        assertThat(eventos).singleElement().isInstanceOfSatisfying(PedidoCreado.class, evento -> {
            assertThat(evento.pedidoId()).isEqualTo(pedido.id());
            assertThat(evento.items()).containsExactly(new PedidoCreado.Item("yerba", 2));
        });
    }

    @Test
    void rechazaProductosQueNoExistenYLosNombraTodos() {
        catalogo.agregar("yerba", "4500.50", 10);

        assertThatThrownBy(() -> servicio.crear(CLARA, List.of(
                new LineaSolicitada("yerba", 1), new LineaSolicitada("mate", 1), new LineaSolicitada("bombilla", 1))))
                .isInstanceOf(ProductosInexistentesException.class)
                .hasMessageContaining("bombilla, mate");
        assertThat(repositorio.pedidos).isEmpty();
    }

    @Test
    void rechazaProductosDadosDeBajaYLosNombra() {
        catalogo.agregar("yerba", "4500.50", 10);
        catalogo.productos.put("mate", new ProductoCatalogo("mate", "Mate de calabaza", new BigDecimal("12000"), 5,
                false));

        assertThatThrownBy(() -> servicio.crear(CLARA, List.of(
                new LineaSolicitada("yerba", 1), new LineaSolicitada("mate", 1))))
                .isInstanceOf(ProductosNoDisponiblesException.class)
                .hasMessage("Estos productos ya no se venden: Mate de calabaza");
        assertThat(repositorio.pedidos).isEmpty();
        assertThat(eventos).isEmpty();
    }

    @Test
    void rechazaSiNoAlcanzaElStock() {
        catalogo.agregar("yerba", "4500.50", 1);

        assertThatThrownBy(() -> servicio.crear(CLARA, List.of(new LineaSolicitada("yerba", 2))))
                .isInstanceOf(StockInsuficienteException.class)
                .hasMessageContaining("se pidieron 2 y hay 1");
        assertThat(repositorio.pedidos).isEmpty();
        assertThat(eventos).isEmpty();
    }

    @Test
    void siElCatalogoNoRespondeNoGuardaNada() {
        catalogo.caido = true;

        assertThatThrownBy(() -> servicio.crear(CLARA, List.of(new LineaSolicitada("yerba", 1))))
                .isInstanceOf(CatalogoNoDisponibleException.class);
        assertThat(repositorio.pedidos).isEmpty();
    }

    @Test
    void rechazaUnPedidoVacioSinConsultarAlCatalogo() {
        assertThatThrownBy(() -> servicio.crear(CLARA, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(catalogo.consultas).isZero();
    }

    @Test
    void confirmaElPedidoCuandoElCatalogoReservaYAvisa() {
        var pedido = pedidoPendiente();

        servicio.confirmar(pedido.id());

        assertThat(repositorio.pedidos.get(pedido.id()).estado()).isEqualTo(EstadoPedido.CONFIRMADO);
        assertThat(eventos).singleElement().isInstanceOfSatisfying(PedidoConfirmado.class, evento -> {
            assertThat(evento.pedidoId()).isEqualTo(pedido.id());
            assertThat(evento.total()).isEqualByComparingTo("9001.00");
        });
    }

    @Test
    void rechazaElPedidoConElMotivoDelCatalogoYAvisa() {
        var pedido = pedidoPendiente();

        servicio.rechazar(pedido.id(), "Stock insuficiente de yerba");

        var guardado = repositorio.pedidos.get(pedido.id());
        assertThat(guardado.estado()).isEqualTo(EstadoPedido.RECHAZADO);
        assertThat(guardado.motivoRechazo()).isEqualTo("Stock insuficiente de yerba");
        assertThat(eventos).singleElement().isInstanceOfSatisfying(PedidoRechazado.class,
                evento -> assertThat(evento.motivo()).isEqualTo("Stock insuficiente de yerba"));
    }

    @Test
    void unaRespuestaRepetidaDelCatalogoNoCambiaNada() {
        var pedido = pedidoPendiente();

        servicio.confirmar(pedido.id());
        servicio.confirmar(pedido.id());
        servicio.rechazar(pedido.id(), "llegó tarde");

        assertThat(repositorio.pedidos.get(pedido.id()).estado()).isEqualTo(EstadoPedido.CONFIRMADO);
        assertThat(eventos).hasSize(1);
    }

    @Test
    void fallaSiLaRespuestaEsDeUnPedidoQueNoExiste() {
        assertThatThrownBy(() -> servicio.confirmar(UUID.randomUUID()))
                .isInstanceOf(PedidoNoEncontradoException.class);
    }

    @Test
    void alCancelarAvisaParaQueElCatalogoDevuelvaElStock() {
        var pedido = pedidoPendiente();
        servicio.confirmar(pedido.id());
        eventos.clear();

        var cancelado = servicio.cancelar(pedido.id(), CLARA);

        assertThat(cancelado.estado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(eventos).singleElement().isInstanceOfSatisfying(PedidoCancelado.class,
                evento -> assertThat(evento.pedidoId()).isEqualTo(pedido.id()));
    }

    @Test
    void siLaReservaLlegaDespuesDeCancelarSeIgnora() {
        var pedido = pedidoPendiente();
        servicio.cancelar(pedido.id(), CLARA);
        eventos.clear();

        servicio.confirmar(pedido.id());

        assertThat(repositorio.pedidos.get(pedido.id()).estado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(eventos).isEmpty();
    }

    @Test
    void elPedidoQuedaANombreDeQuienLoHizo() {
        assertThat(pedidoPendiente().clienteId()).isEqualTo("id-de-clara");
    }

    @Test
    void unClienteNoVeNiCancelaLosPedidosDeOtro() {
        var pedido = pedidoPendiente();

        assertThatThrownBy(() -> servicio.obtener(pedido.id(), OTRO))
                .as("responde como si no existiera, para no confirmar que ese id existe")
                .isInstanceOf(PedidoNoEncontradoException.class);
        assertThatThrownBy(() -> servicio.cancelar(pedido.id(), OTRO))
                .isInstanceOf(PedidoNoEncontradoException.class);
        assertThat(repositorio.pedidos.get(pedido.id()).estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(eventos).isEmpty();
    }

    @Test
    void unAdministradorVeYCancelaCualquierPedido() {
        var pedido = pedidoPendiente();

        assertThat(servicio.obtener(pedido.id(), ADMIN).id()).isEqualTo(pedido.id());
        assertThat(servicio.cancelar(pedido.id(), ADMIN).estado()).isEqualTo(EstadoPedido.CANCELADO);
    }

    @Test
    void cadaClienteListaSoloSusPedidosYElAdministradorTodos() {
        var deClara = pedidoPendiente();
        var delOtro = servicio.crear(OTRO, List.of(new LineaSolicitada("yerba", 1)));

        assertThat(servicio.listar(CLARA)).extracting(Pedido::id).containsExactly(deClara.id());
        assertThat(servicio.listar(OTRO)).extracting(Pedido::id).containsExactly(delOtro.id());
        assertThat(servicio.listar(ADMIN)).extracting(Pedido::id).containsExactlyInAnyOrder(deClara.id(), delOtro.id());
    }

    private Pedido pedidoPendiente() {
        catalogo.agregar("yerba", "4500.50", 10);
        var pedido = servicio.crear(CLARA, List.of(new LineaSolicitada("yerba", 2)));
        eventos.clear();
        return pedido;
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
        public Pedido actualizar(Pedido pedido) {
            return guardar(pedido);
        }

        @Override
        public Optional<Pedido> buscarPorId(UUID id) {
            return Optional.ofNullable(pedidos.get(id));
        }

        @Override
        public List<Pedido> listar() {
            return new ArrayList<>(pedidos.values());
        }

        @Override
        public List<Pedido> listarDe(String clienteId) {
            return pedidos.values().stream().filter(p -> p.esDe(clienteId)).toList();
        }
    }
}
