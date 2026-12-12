package com.meratim.capypedidos.notificaciones.infraestructura;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
class KafkaConfig {

    /**
     * Un aviso que falla se reintenta 3 veces, con un segundo entre intentos. Si sigue
     * fallando, se registra el error y se sigue con el próximo: un mail perdido no puede
     * frenar los avisos de todos los demás pedidos.
     */
    @Bean
    CommonErrorHandler manejadorDeErroresDeKafka() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, 3));
    }
}
