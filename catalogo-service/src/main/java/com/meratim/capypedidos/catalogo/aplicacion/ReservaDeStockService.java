package com.meratim.capypedidos.catalogo.aplicacion;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.summingInt;
import static java.util.stream.Collectors.toMap;

import com.meratim.capypedidos.catalogo.aplicacion.eventos.StockRechazado;
import com.meratim.capypedidos.catalogo.aplicacion.eventos.StockReservado;
import com.meratim.capypedidos.catalogo.dominio.Producto;
import com.meratim.capypedidos.catalogo.dominio.ProductoRepositorio;
import com.meratim.capypedidos.catalogo.dominio.Reserva;
import com.meratim.capypedidos.catalogo.dominio.ReservaRepositorio;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El paso del catálogo en la saga del pedido: reserva todo el stock del pedido o nada.
 *
 * <p>Corre en una transacción de MongoDB que abarca el stock, la reserva y el evento. Así
 * nunca queda stock descontado sin aviso, ni aviso sin stock descontado.
 */
@Service
public class ReservaDeStockService {

    private static final Logger log = LoggerFactory.getLogger(ReservaDeStockService.class);

    private final ProductoRepositorio productos;
    private final ReservaRepositorio reservas;
    private final RegistroDeEventos eventos;
    private final Clock reloj;

    public ReservaDeStockService(ProductoRepositorio productos, ReservaRepositorio reservas,
            RegistroDeEventos eventos, Clock reloj) {
        this.productos = productos;
        this.reservas = reservas;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Transactional
    public void reservar(UUID pedidoId, List<Reserva.Linea> lineas) {
        // Kafka entrega al menos una vez: si el pedido ya se resolvió, el evento es un repetido.
        if (reservas.buscar(pedidoId).isPresent()) {
            log.info("El pedido {} ya tenía su reserva resuelta; se ignora el evento repetido", pedidoId);
            return;
        }

        var cantidades = sumarPorProducto(lineas);
        var ahora = reloj.instant();
        var motivo = motivoDeRechazo(cantidades);

        if (motivo.isPresent()) {
            reservas.guardar(Reserva.rechazada(pedidoId, lineas, motivo.get(), ahora));
            eventos.registrar(new StockRechazado(pedidoId, motivo.get(), ahora));
            return;
        }

        cantidades.forEach((productoId, cantidad) -> {
            if (!productos.descontarStock(productoId, cantidad)) {
                throw new StockCambioMientrasSeReservabaException(productoId);
            }
        });
        reservas.guardar(Reserva.reservada(pedidoId, lineas, ahora));
        eventos.registrar(new StockReservado(pedidoId, ahora));
    }

    /**
     * Compensación de la saga: el pedido se canceló y el stock reservado vuelve al catálogo.
     * Es idempotente: una reserva ya devuelta, o que nunca apartó stock, no se toca.
     */
    @Transactional
    public void devolver(UUID pedidoId) {
        var reserva = reservas.buscar(pedidoId);
        if (reserva.isEmpty()) {
            // Kafka mantiene el orden por pedido: no debería llegar la cancelación antes que el pedido.
            log.warn("Se canceló el pedido {} pero el catálogo no tiene su reserva", pedidoId);
            return;
        }
        if (!reserva.get().tieneStockApartado()) {
            log.info("La reserva del pedido {} está {}; no hay stock para devolver", pedidoId,
                    reserva.get().estado());
            return;
        }
        sumarPorProducto(reserva.get().lineas()).forEach((productoId, cantidad) -> {
            if (!productos.devolverStock(productoId, cantidad)) {
                log.warn("No se devolvió el stock de {} del pedido {}: el producto ya no existe",
                        productoId, pedidoId);
            }
        });
        reservas.actualizar(reserva.get().devuelta());
    }

    /** Si el mismo producto viene en varias líneas, lo que importa es el total. */
    private static Map<String, Integer> sumarPorProducto(List<Reserva.Linea> lineas) {
        return lineas.stream().collect(groupingBy(Reserva.Linea::productoId, LinkedHashMap::new,
                summingInt(Reserva.Linea::cantidad)));
    }

    private Optional<String> motivoDeRechazo(Map<String, Integer> cantidades) {
        var existentes = productos.buscarPorIds(cantidades.keySet()).stream()
                .collect(toMap(Producto::id, Function.identity()));

        var problemas = cantidades.entrySet().stream()
                .map(pedido -> problema(existentes.get(pedido.getKey()), pedido.getKey(), pedido.getValue()))
                .flatMap(Optional::stream)
                .collect(joining("; "));
        return problemas.isEmpty() ? Optional.empty() : Optional.of(problemas);
    }

    private static Optional<String> problema(Producto producto, String productoId, int pedido) {
        if (producto == null) {
            return Optional.of("No existe el producto " + productoId);
        }
        if (!producto.activo()) {
            return Optional.of(producto.nombre() + " ya no se vende");
        }
        if (producto.stock() < pedido) {
            return Optional.of("Stock insuficiente de %s: se pidieron %d y hay %d"
                    .formatted(producto.nombre(), pedido, producto.stock()));
        }
        return Optional.empty();
    }
}
