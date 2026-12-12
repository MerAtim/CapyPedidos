package com.meratim.capypedidos.notificaciones.infraestructura;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Los campos que notificaciones usa de los eventos de pedidos. No comparte clases con
 * pedidos: ignora lo que no conoce.
 *
 * @param total solo en PedidoConfirmado
 * @param motivo solo en PedidoRechazado
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record EventoDePedidoMensaje(UUID pedidoId, BigDecimal total, String motivo) {
}
