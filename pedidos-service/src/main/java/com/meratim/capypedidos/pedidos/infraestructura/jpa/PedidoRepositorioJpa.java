package com.meratim.capypedidos.pedidos.infraestructura.jpa;

import com.meratim.capypedidos.pedidos.dominio.Pedido;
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
}
