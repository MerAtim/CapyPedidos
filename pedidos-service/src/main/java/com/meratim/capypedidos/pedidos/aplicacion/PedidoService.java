package com.meratim.capypedidos.pedidos.aplicacion;

import com.meratim.capypedidos.pedidos.aplicacion.eventos.PedidoCreado;
import com.meratim.capypedidos.pedidos.dominio.ItemPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import com.meratim.capypedidos.pedidos.dominio.PedidoNoEncontradoException;
import com.meratim.capypedidos.pedidos.dominio.PedidoRepositorio;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** Casos de uso de los pedidos. */
@Service
public class PedidoService {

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
    public Pedido crear(List<LineaSolicitada> lineas) {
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

        var items = lineas.stream().map(linea -> {
            var producto = productos.get(linea.productoId());
            if (producto.stock() < linea.cantidad()) {
                throw new StockInsuficienteException(producto.id(), linea.cantidad(), producto.stock());
            }
            return new ItemPedido(producto.id(), linea.cantidad(), producto.precio());
        }).toList();

        var pedido = Pedido.nuevo(items, reloj.instant());
        return transaccion.execute(estado -> {
            var guardado = repositorio.guardar(pedido);
            eventos.registrar(PedidoCreado.de(guardado));
            return guardado;
        });
    }

    public Pedido obtener(UUID id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new PedidoNoEncontradoException(id));
    }

    public List<Pedido> listar() {
        return repositorio.listar();
    }
}
