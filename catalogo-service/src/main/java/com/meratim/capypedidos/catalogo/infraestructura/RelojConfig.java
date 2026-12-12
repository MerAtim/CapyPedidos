package com.meratim.capypedidos.catalogo.infraestructura;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** El reloj se inyecta para que los tests puedan fijar la hora. */
@Configuration(proxyBeanMethods = false)
class RelojConfig {

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }
}
