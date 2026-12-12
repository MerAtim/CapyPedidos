package com.meratim.capypedidos.pedidos.aplicacion.eventos;

import java.time.Instant;
import java.util.UUID;

/**
 * Un hecho que pedidos le cuenta al resto del sistema. Es el contrato público del servicio:
 * otros servicios dependen de estos campos, así que se agregan campos pero no se quitan.
 */
public sealed interface EventoDePedido permits PedidoCreado, PedidoConfirmado, PedidoRechazado,
        PedidoCancelado {

    UUID pedidoId();

    Instant ocurridoEn();

    /** El nombre con el que viaja en Kafka, en el encabezado {@code tipo}. */
    default String tipo() {
        return getClass().getSimpleName();
    }
}
