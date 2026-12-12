package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import com.meratim.capypedidos.pedidos.dominio.PedidoNoEncontradoException;
import com.meratim.capypedidos.pedidos.dominio.TransicionInvalidaException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import tools.jackson.core.JacksonException;

@Configuration(proxyBeanMethods = false)
class ConsumoDeEventosConfig {

    private static final Logger log = LoggerFactory.getLogger(ConsumoDeEventosConfig.class);
    private static final String SUFIJO_DLT = ".DLT";

    /** Donde terminan los eventos del catálogo que pedidos no pudo procesar. */
    @Bean
    NewTopic topicoDeDescartados(@Value("${capypedidos.topicos.catalogo}") String catalogo) {
        return TopicBuilder.name(catalogo + SUFIJO_DLT).partitions(1).replicas(1).build();
    }

    /**
     * Un mensaje que falla se reintenta con espera creciente (0,5 s, 1 s, 2 s, 4 s), por
     * ejemplo si la base estuvo caída un momento. Si sigue fallando, va a la cola de
     * descartados y no frena al resto. Lo que no se arregla reintentando va directo.
     */
    @Bean
    CommonErrorHandler manejadorDeErroresDeKafka(KafkaTemplate<String, String> kafka) {
        var descartados = new DeadLetterPublishingRecoverer(kafka,
                (registro, error) -> {
                    log.error("Se descarta el evento del pedido {} (offset {} de {}) y va a {}{}",
                            registro.key(), registro.offset(), registro.topic(), registro.topic(), SUFIJO_DLT, error);
                    return new TopicPartition(registro.topic() + SUFIJO_DLT, 0);
                });
        var espera = new ExponentialBackOffWithMaxRetries(4);
        espera.setInitialInterval(500);
        espera.setMultiplier(2);
        var manejador = new DefaultErrorHandler(descartados, espera);
        manejador.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class,
                PedidoNoEncontradoException.class, TransicionInvalidaException.class);
        return manejador;
    }
}
