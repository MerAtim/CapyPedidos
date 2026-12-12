package com.meratim.capypedidos.notificaciones.aplicacion;

import java.util.UUID;

/** Un aviso para el cliente que hizo el pedido. */
public record Notificacion(UUID pedidoId, String asunto, String cuerpo) {
}
