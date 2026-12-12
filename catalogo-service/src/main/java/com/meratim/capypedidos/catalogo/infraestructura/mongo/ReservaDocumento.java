package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import com.meratim.capypedidos.catalogo.dominio.Reserva;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Una reserva en MongoDB. El id es el del pedido: la unicidad de {@code _id} es la que
 * garantiza que un pedido no se reserve dos veces, incluso con dos mensajes a la vez.
 */
@Document("reservas")
record ReservaDocumento(@Id String pedidoId, List<LineaDocumento> lineas, String estado, String motivo,
        Instant creadaEn) {

    record LineaDocumento(String productoId, int cantidad) {
    }

    static ReservaDocumento desde(Reserva reserva) {
        return new ReservaDocumento(reserva.pedidoId().toString(),
                reserva.lineas().stream().map(l -> new LineaDocumento(l.productoId(), l.cantidad())).toList(),
                reserva.estado().name(), reserva.motivo(), reserva.creadaEn());
    }

    Reserva aDominio() {
        return new Reserva(UUID.fromString(pedidoId),
                lineas.stream().map(l -> new Reserva.Linea(l.productoId(), l.cantidad())).toList(),
                Reserva.Estado.valueOf(estado), motivo, creadaEn);
    }
}
