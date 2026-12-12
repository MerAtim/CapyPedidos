package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;

/** Lo que el catálogo necesita del evento {@code PedidoCancelado}. */
@JsonIgnoreProperties(ignoreUnknown = true)
record PedidoCanceladoMensaje(UUID pedidoId) {
}
