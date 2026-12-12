package com.meratim.capypedidos.pedidos.aplicacion;

import com.meratim.capypedidos.pedidos.dominio.ItemPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import com.meratim.capypedidos.pedidos.dominio.PedidoNoEncontradoException;
import com.meratim.capypedidos.pedidos.dominio.PedidoRepositorio;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Casos de uso de los pedidos. */
@Service
public class PedidoService {

    private final PedidoRepositorio repositorio;
    private final Clock reloj;

    public PedidoService(PedidoRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    public Pedido crear(List<ItemPedido> items) {
        return repositorio.guardar(Pedido.nuevo(items, reloj.instant()));
    }

    public Pedido obtener(UUID id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new PedidoNoEncontradoException(id));
    }

    public List<Pedido> listar() {
        return repositorio.listar();
    }
}
