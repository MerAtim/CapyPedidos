package com.meratim.capypedidos.pedidos.aplicacion;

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

/** Casos de uso de los pedidos. */
@Service
public class PedidoService {

    private final PedidoRepositorio repositorio;
    private final Catalogo catalogo;
    private final Clock reloj;

    public PedidoService(PedidoRepositorio repositorio, Catalogo catalogo, Clock reloj) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
        this.reloj = reloj;
    }

    /**
     * Crea un pedido con los precios del catálogo. Comprueba que haya stock, pero todavía no lo
     * reserva: entre esta consulta y la compra otro pedido podría llevarse el último. La reserva
     * llega en la fase 3, con una Saga sobre Kafka.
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

        return repositorio.guardar(Pedido.nuevo(items, reloj.instant()));
    }

    public Pedido obtener(UUID id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new PedidoNoEncontradoException(id));
    }

    public List<Pedido> listar() {
        return repositorio.listar();
    }
}
