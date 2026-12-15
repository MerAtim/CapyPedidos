package com.meratim.capypedidos.pedidos.aplicacion;

import com.meratim.capypedidos.pedidos.aplicacion.eventos.EventoDePedido;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoCancelado;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoConfirmado;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoCreado;
import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoRechazado;
import com.meratim.capypedidos.pedidos.dominio.ItemPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import com.meratim.capypedidos.pedidos.dominio.PedidoNoEncontradoException;
import com.meratim.capypedidos.pedidos.dominio.PedidoRepositorio;
import java.time.Clock;
import java.time.Instant;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** Casos de uso de los pedidos. */
@Service
public class PedidoService {

    private static final Logger log = LoggerFactory.getLogger(PedidoService.class);

    private final PedidoRepositorio repositorio;
    private final Catalogo catalogo;
    private final RegistroDeEventos eventos;
    private final TransactionOperations transaccion;
    private final Clock reloj;

    public PedidoService(PedidoRepositorio repositorio, Catalogo catalogo, RegistroDeEventos eventos,
            TransactionOperations transaccion, Clock reloj) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
        this.eventos = eventos;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /**
     * Crea un pedido pendiente con los precios del catálogo y avisa con {@link PedidoCreado}.
     * La consulta de stock solo sirve para rechazar rápido lo imposible: quien reserva de verdad
     * es el catálogo al recibir el evento, porque entre la consulta y la compra otro pedido
     * podría llevarse el último.
     *
     * <p>El pedido y su evento se guardan en la misma transacción (patrón outbox). La consulta
     * al catálogo queda afuera a propósito: no tiene sentido tener una conexión a la base
     * tomada mientras se espera a otro servicio.
     */
    public Pedido crear(Solicitante solicitante, List<LineaSolicitada> lineas) {
        if (lineas.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe tener al menos un ítem");
        }
        var ids = lineas.stream().map(LineaSolicitada::productoId).collect(Collectors.toSet());
        Map<String, ProductoCatalogo> productos = catalogo.buscar(ids).stream()
                .collect(Collectors.toMap(ProductoCatalogo::id, Function.identity()));

        var inexistentes = new TreeSet<>(ids);
        inexistentes.removeAll(productos.keySet());
        if (!inexistentes.isEmpty()) {
            throw new ProductosInexistentesException(inexistentes);
        }
        // Es un aviso temprano: el catálogo vuelve a controlarlo al reservar, por si se da de baja en el medio.
        var dadosDeBaja = productos.values().stream()
                .filter(producto -> !producto.disponible())
                .map(ProductoCatalogo::nombre)
                .collect(Collectors.toCollection(TreeSet::new));
        if (!dadosDeBaja.isEmpty()) {
            throw new ProductosNoDisponiblesException(dadosDeBaja);
        }

        var items = lineas.stream().map(linea -> {
            var producto = productos.get(linea.productoId());
            if (producto.stock() < linea.cantidad()) {
                throw new StockInsuficienteException(producto.id(), linea.cantidad(), producto.stock());
            }
            return new ItemPedido(producto.id(), linea.cantidad(), producto.precio());
        }).toList();

        var pedido = Pedido.nuevo(solicitante.clienteId(), items, reloj.instant());
        return transaccion.execute(estado -> {
            var guardado = repositorio.guardar(pedido);
            eventos.registrar(PedidoCreado.de(guardado));
            return guardado;
        });
    }

    /** El catálogo reservó el stock: el pedido se confirma. */
    public void confirmar(UUID id) {
        resolver(id, Pedido::confirmar, PedidoConfirmado::de);
    }

    /** El catálogo no pudo reservar el stock: el pedido se rechaza con su motivo. */
    public void rechazar(UUID id, String motivo) {
        resolver(id, pedido -> pedido.rechazar(motivo), PedidoRechazado::de);
    }

    /**
     * Cancela el pedido y avisa con {@link PedidoCancelado}: es la compensación de la saga.
     * Pedidos no toca el stock; el catálogo lo devuelve al recibir el evento.
     */
    public Pedido cancelar(UUID id, Solicitante solicitante) {
        return transaccion.execute(estado -> {
            var cancelado = repositorio.actualizar(obtener(id, solicitante).cancelar());
            eventos.registrar(new PedidoCancelado(id, reloj.instant()));
            return cancelado;
        });
    }

    /**
     * Aplica la respuesta del catálogo. Si el pedido ya no está pendiente, la respuesta es un
     * evento repetido (Kafka entrega al menos una vez) o llegó después de una cancelación, y se
     * ignora: así es idempotente.
     */
    private void resolver(UUID id, UnaryOperator<Pedido> transicion,
            BiFunction<Pedido, Instant, EventoDePedido> evento) {
        transaccion.executeWithoutResult(estado -> {
            var pedido = obtener(id);
            if (!pedido.estaPendiente()) {
                log.info("El pedido {} ya estaba {}; se ignora la respuesta repetida", id, pedido.estado());
                return;
            }
            var resuelto = repositorio.actualizar(transicion.apply(pedido));
            eventos.registrar(evento.apply(resuelto, reloj.instant()));
        });
    }

    /** Para uso interno, como las respuestas del catálogo: no controla de quién es el pedido. */
    public Pedido obtener(UUID id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new PedidoNoEncontradoException(id));
    }

    /**
     * El pedido, si el solicitante lo puede ver. Si es de otro cliente responde como si no
     * existiera: un 403 confirmaría que ese id existe.
     */
    public Pedido obtener(UUID id, Solicitante solicitante) {
        var pedido = obtener(id);
        if (!solicitante.puedeVer(pedido)) {
            throw new PedidoNoEncontradoException(id);
        }
        return pedido;
    }

    /** Un cliente ve sus pedidos, del más nuevo al más viejo; un administrador, todos. */
    public List<Pedido> listar(Solicitante solicitante) {
        return solicitante.esAdministrador() ? repositorio.listar() : repositorio.listarDe(solicitante.clienteId());
    }
}
