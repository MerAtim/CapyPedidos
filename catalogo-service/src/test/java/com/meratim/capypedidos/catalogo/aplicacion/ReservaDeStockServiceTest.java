package com.meratim.capypedidos.catalogo.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.meratim.capypedidos.catalogo.aplicacion.eventos.EventoDeCatalogo;
import com.meratim.capypedidos.catalogo.aplicacion.eventos.StockRechazado;
import com.meratim.capypedidos.catalogo.aplicacion.eventos.StockReservado;
import com.meratim.capypedidos.catalogo.dominio.Producto;
import com.meratim.capypedidos.catalogo.dominio.ProductoRepositorio;
import com.meratim.capypedidos.catalogo.dominio.Reserva;
import com.meratim.capypedidos.catalogo.dominio.ReservaRepositorio;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReservaDeStockServiceTest {

    static final Instant AHORA = Instant.parse("2026-12-12T15:00:00Z");

    ProductosEnMemoria productos;
    ReservasEnMemoria reservas;
    List<EventoDeCatalogo> eventos;
    ReservaDeStockService servicio;

    @BeforeEach
    void preparar() {
        productos = new ProductosEnMemoria();
        reservas = new ReservasEnMemoria();
        eventos = new ArrayList<>();
        servicio = new ReservaDeStockService(productos, reservas, eventos::add, Clock.fixed(AHORA, ZoneOffset.UTC));
        productos.agregar("yerba", "Yerba", 10);
        productos.agregar("azucar", "Azúcar", 2);
    }

    @Test
    void reservaTodoElStockDelPedidoYAvisa() {
        var pedido = UUID.randomUUID();

        servicio.reservar(pedido, List.of(new Reserva.Linea("yerba", 3), new Reserva.Linea("azucar", 2)));

        assertThat(productos.stock("yerba")).isEqualTo(7);
        assertThat(productos.stock("azucar")).isZero();
        assertThat(reservas.buscar(pedido)).get().extracting(Reserva::estado).isEqualTo(Reserva.Estado.RESERVADA);
        assertThat(eventos).containsExactly(new StockReservado(pedido, AHORA));
    }

    @Test
    void siUnProductoNoAlcanzaNoReservaNadaYExplicaPorQue() {
        var pedido = UUID.randomUUID();

        servicio.reservar(pedido, List.of(new Reserva.Linea("yerba", 3), new Reserva.Linea("azucar", 5)));

        assertThat(productos.stock("yerba")).isEqualTo(10);
        assertThat(productos.stock("azucar")).isEqualTo(2);
        assertThat(reservas.buscar(pedido)).get().extracting(Reserva::estado).isEqualTo(Reserva.Estado.RECHAZADA);
        assertThat(eventos).singleElement().isInstanceOfSatisfying(StockRechazado.class,
                rechazo -> assertThat(rechazo.motivo()).isEqualTo("Stock insuficiente de Azúcar: se pidieron 5 y hay 2"));
    }

    @Test
    void rechazaSiElProductoYaNoExiste() {
        var pedido = UUID.randomUUID();

        servicio.reservar(pedido, List.of(new Reserva.Linea("borrado", 1)));

        assertThat(eventos).singleElement().isInstanceOfSatisfying(StockRechazado.class,
                rechazo -> assertThat(rechazo.motivo()).isEqualTo("No existe el producto borrado"));
    }

    @Test
    void rechazaSiElProductoSeDioDeBaja() {
        productos.datos.put("yerba", productos.datos.get("yerba").darDeBaja());
        var pedido = UUID.randomUUID();

        servicio.reservar(pedido, List.of(new Reserva.Linea("yerba", 1)));

        assertThat(productos.stock("yerba")).isEqualTo(10);
        assertThat(reservas.buscar(pedido)).get().extracting(Reserva::motivo).asString()
                .contains("Yerba ya no se vende");
    }

    @Test
    void sumaLasLineasDelMismoProductoAntesDeComparar() {
        var pedido = UUID.randomUUID();

        servicio.reservar(pedido, List.of(new Reserva.Linea("azucar", 1), new Reserva.Linea("azucar", 2)));

        assertThat(productos.stock("azucar")).isEqualTo(2);
        assertThat(eventos).singleElement().isInstanceOf(StockRechazado.class);
    }

    @Test
    void unEventoRepetidoNoReservaDosVeces() {
        var pedido = UUID.randomUUID();
        var lineas = List.of(new Reserva.Linea("yerba", 4));

        servicio.reservar(pedido, lineas);
        servicio.reservar(pedido, lineas);

        assertThat(productos.stock("yerba")).isEqualTo(6);
        assertThat(eventos).hasSize(1);
    }

    @Test
    void siOtroPedidoSeLlevaElStockEnElMedioFallaParaQueSeReintente() {
        productos.robarAntesDeDescontar = true;

        assertThatThrownBy(() -> servicio.reservar(UUID.randomUUID(), List.of(new Reserva.Linea("yerba", 1))))
                .isInstanceOf(StockCambioMientrasSeReservabaException.class);
        assertThat(eventos).isEmpty();
    }

    @Test
    void alCancelarseElPedidoDevuelveElStockReservado() {
        var pedido = UUID.randomUUID();
        servicio.reservar(pedido, List.of(new Reserva.Linea("yerba", 3), new Reserva.Linea("azucar", 2)));

        servicio.devolver(pedido);

        assertThat(productos.stock("yerba")).isEqualTo(10);
        assertThat(productos.stock("azucar")).isEqualTo(2);
        assertThat(reservas.buscar(pedido)).get().extracting(Reserva::estado).isEqualTo(Reserva.Estado.DEVUELTA);
    }

    @Test
    void unaCancelacionRepetidaNoDevuelveDosVeces() {
        var pedido = UUID.randomUUID();
        servicio.reservar(pedido, List.of(new Reserva.Linea("yerba", 3)));

        servicio.devolver(pedido);
        servicio.devolver(pedido);

        assertThat(productos.stock("yerba")).isEqualTo(10);
    }

    @Test
    void siLaReservaFueRechazadaNoHayNadaQueDevolver() {
        var pedido = UUID.randomUUID();
        servicio.reservar(pedido, List.of(new Reserva.Linea("azucar", 5)));

        servicio.devolver(pedido);

        assertThat(productos.stock("azucar")).isEqualTo(2);
        assertThat(reservas.buscar(pedido)).get().extracting(Reserva::estado).isEqualTo(Reserva.Estado.RECHAZADA);
    }

    @Test
    void siNoConoceElPedidoNoHaceNada() {
        servicio.devolver(UUID.randomUUID());

        assertThat(productos.stock("yerba")).isEqualTo(10);
    }

    static class ProductosEnMemoria implements ProductoRepositorio {

        final Map<String, Producto> datos = new HashMap<>();
        boolean robarAntesDeDescontar;

        void agregar(String id, String nombre, int stock) {
            datos.put(id, new Producto(id, nombre, null, new BigDecimal("100.00"), stock, true));
        }

        int stock(String id) {
            return datos.get(id).stock();
        }

        @Override
        public boolean descontarStock(String id, int cantidad) {
            var producto = datos.get(id);
            if (robarAntesDeDescontar || producto == null || !producto.activo() || producto.stock() < cantidad) {
                return false;
            }
            datos.put(id, producto.conStock(producto.stock() - cantidad));
            return true;
        }

        @Override
        public boolean devolverStock(String id, int cantidad) {
            var producto = datos.get(id);
            if (producto == null) {
                return false;
            }
            datos.put(id, producto.conStock(producto.stock() + cantidad));
            return true;
        }

        @Override
        public List<Producto> buscarPorIds(Collection<String> ids) {
            return ids.stream().map(datos::get).filter(p -> p != null).toList();
        }

        @Override
        public Producto guardar(Producto producto) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Producto> reponerStock(String id, int cantidad) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Producto> buscarPorNombre(String nombre) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Producto> buscarPorId(String id) {
            return Optional.ofNullable(datos.get(id));
        }

        @Override
        public List<Producto> listarActivos() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Producto> listarDadosDeBaja() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Producto> actualizarSinTocarStock(Producto producto) {
            throw new UnsupportedOperationException();
        }
    }

    static class ReservasEnMemoria implements ReservaRepositorio {

        final Map<UUID, Reserva> datos = new HashMap<>();

        @Override
        public Optional<Reserva> buscar(UUID pedidoId) {
            return Optional.ofNullable(datos.get(pedidoId));
        }

        @Override
        public void guardar(Reserva reserva) {
            datos.put(reserva.pedidoId(), reserva);
        }

        @Override
        public void actualizar(Reserva reserva) {
            datos.put(reserva.pedidoId(), reserva);
        }
    }
}
