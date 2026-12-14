package com.meratim.capypedidos.pedidos.infraestructura.jpa;

import com.meratim.capypedidos.pedidos.dominio.Pedido;
import com.meratim.capypedidos.pedidos.dominio.PedidoNoEncontradoException;
import com.meratim.capypedidos.pedidos.dominio.PedidoRepositorio;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptador: implementa el puerto del dominio con Spring Data JPA. */
@Repository
class PedidoRepositorioJpa implements PedidoRepositorio {

    private final PedidoJpaRepository jpa;

    PedidoRepositorioJpa(PedidoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public Pedido guardar(Pedido pedido) {
        return jpa.save(PedidoEntidad.nueva(pedido)).aDominio();
    }

    /**
     * Si el pedido se leyó en la misma transacción, la entidad ya está cargada con su versión:
     * un cambio concurrente hace fallar el commit en lugar de perderse.
     */
    @Override
    @Transactional
    public Pedido actualizar(Pedido pedido) {
        var entidad = jpa.findById(pedido.id()).orElseThrow(() -> new PedidoNoEncontradoException(pedido.id()));
        entidad.actualizarEstado(pedido);
        return entidad.aDominio();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Pedido> buscarPorId(UUID id) {
        return jpa.findById(id).map(PedidoEntidad::aDominio);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Pedido> listar() {
        return jpa.findAll().stream().map(PedidoEntidad::aDominio).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Pedido> listarDe(String clienteId) {
        return jpa.findByClienteIdOrderByCreadoEnDesc(clienteId).stream().map(PedidoEntidad::aDominio).toList();
    }
}
