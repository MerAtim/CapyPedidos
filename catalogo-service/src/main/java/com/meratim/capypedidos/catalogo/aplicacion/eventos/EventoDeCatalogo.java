package com.meratim.capypedidos.catalogo.aplicacion.eventos;

import java.time.Instant;
import java.util.UUID;

/**
 * Un hecho que el catálogo le cuenta al resto del sistema. Es su contrato público: se
 * agregan campos pero no se quitan.
 */
public sealed interface EventoDeCatalogo permits StockReservado, StockRechazado {

    UUID pedidoId();

    Instant ocurridoEn();

    /** El nombre con el que viaja en Kafka, en el encabezado {@code tipo}. */
    default String tipo() {
        return getClass().getSimpleName();
    }
}
