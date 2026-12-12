package com.meratim.capypedidos.gateway;

import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.observation.ClientRequestObservationContext;
import org.springframework.http.server.reactive.observation.ServerRequestObservationContext;

/** Deja fuera de las trazas lo que no es trabajo del negocio y llenaría Zipkin de ruido. */
@Configuration(proxyBeanMethods = false)
class TrazasConfig {

    /**
     * Descarta los requests al actuator, como los healthchecks de Docker, y las llamadas del
     * cliente de Eureka, que consulta el registro cada 5 s.
     */
    @Bean
    ObservationPredicate sinActuatorNiEureka() {
        return (nombre, contexto) -> !(contexto instanceof ServerRequestObservationContext request
                && request.getCarrier().getPath().value().startsWith("/actuator"))
                && !(contexto instanceof ClientRequestObservationContext llamada
                        && llamada.getCarrier() != null
                        && llamada.getCarrier().getURI().getPath().startsWith("/eureka/"));
    }
}
