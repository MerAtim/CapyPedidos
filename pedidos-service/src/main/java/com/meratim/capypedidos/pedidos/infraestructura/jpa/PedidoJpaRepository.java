package com.meratim.capypedidos.pedidos.infraestructura.jpa;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PedidoJpaRepository extends JpaRepository<PedidoEntidad, UUID> {
}
