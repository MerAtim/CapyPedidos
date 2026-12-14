package com.meratim.capypedidos.pedidos.infraestructura.jpa;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PedidoJpaRepository extends JpaRepository<PedidoEntidad, UUID> {

    List<PedidoEntidad> findByClienteIdOrderByCreadoEnDesc(String clienteId);
}
