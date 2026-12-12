package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.common.header.Headers;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Lleva la traza a través del outbox.
 *
 * <p>El evento se publica después, desde otro hilo, así que la traza del request que lo generó
 * se perdería. Para no cortarla, al registrar el evento se guarda el contexto de la traza
 * (el encabezado W3C {@code traceparent}) y al publicarlo se continúa desde ahí.
 */
@Component
class ContextoDeTraza {

    private static final TypeReference<Map<String, String>> MAPA = new TypeReference<>() {
    };

    private final Tracer tracer;
    private final Propagator propagador;
    private final ObjectMapper json;

    ContextoDeTraza(Tracer tracer, Propagator propagador, ObjectMapper json) {
        this.tracer = tracer;
        this.propagador = propagador;
        this.json = json;
    }

    /** El contexto de la traza en curso, listo para guardar; {@code null} si no hay ninguna. */
    String capturar() {
        var actual = tracer.currentSpan();
        if (actual == null) {
            return null;
        }
        Map<String, String> campos = new HashMap<>();
        propagador.inject(actual.context(), campos, Map::put);
        return campos.isEmpty() ? null : json.writeValueAsString(campos);
    }

    /**
     * Abre el span de la publicación como hijo de la traza guardada (o como una traza nueva si
     * el evento no tenía) y escribe su contexto en los encabezados del mensaje, para que el
     * consumidor la continúe.
     */
    Span iniciarPublicacion(String contextoGuardado, String tipo, Headers encabezados) {
        Map<String, String> campos = contextoGuardado == null ? Map.of() : json.readValue(contextoGuardado, MAPA);
        var span = propagador.extract(campos, Map::get)
                .name("publicar " + tipo)
                .kind(Span.Kind.PRODUCER)
                .start();
        propagador.inject(span.context(), encabezados,
                (destino, clave, valor) -> destino.remove(clave).add(clave, valor.getBytes(StandardCharsets.UTF_8)));
        return span;
    }
}
