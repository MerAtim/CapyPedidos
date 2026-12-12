package com.meratim.capypedidos.notificaciones.infraestructura;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Recuerda los últimos eventos avisados para no mandar dos veces el mismo mail cuando Kafka
 * entrega un evento repetido.
 *
 * <p>Vive en memoria a propósito: el servicio no tiene base de datos. Cubre lo habitual, que
 * es un repetido a los pocos segundos; tras un reinicio podría escaparse un duplicado. Si
 * eso no fuera aceptable, estos ids irían a una tabla con clave única.
 */
@Component
class EventosYaProcesados {

    private static final int CAPACIDAD = 10_000;

    private final Set<String> ids = Collections.newSetFromMap(new LinkedHashMap<>(16, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> masViejo) {
            return size() > CAPACIDAD;
        }
    });

    /** @return {@code true} si es la primera vez que se ve este evento */
    synchronized boolean marcar(String eventoId) {
        return ids.add(eventoId);
    }

    /** Si el aviso falló, se olvida el evento para que el reintento lo vuelva a intentar. */
    synchronized void olvidar(String eventoId) {
        ids.remove(eventoId);
    }
}
