package com.meratim.capypedidos.notificaciones.infraestructura;

import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;

/** Deja fuera de las trazas lo que no es trabajo del negocio y llenaría Zipkin de ruido. */
@Configuration(proxyBeanMethods = false)
class TrazasConfig {

    /**
     * Descarta las tareas programadas (el relay del outbox corre cada medio segundo; cada evento
     * que publica sí tiene su span) y los requests al actuator, como los healthchecks de Docker.
     */
    @Bean
    ObservationPredicate sinTareasProgramadasNiActuator() {
        return (nombre, contexto) -> !nombre.startsWith("tasks.scheduled")
                && !(contexto instanceof ServerRequestObservationContext request
                        && request.getCarrier().getRequestURI().startsWith("/actuator"));
    }
}
