package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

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
import org.springframework.scheduling.annotation.EnableScheduling;
import tools.jackson.core.JacksonException;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);
    static final String SUFIJO_DLT = ".DLT";

    /** El catálogo es el dueño de su tópico: lo crea con las particiones que necesita. */
    @Bean
    NewTopic topicoDeCatalogo(@Value("${capypedidos.topicos.catalogo}") String nombre) {
        return TopicBuilder.name(nombre).partitions(3).replicas(1).build();
    }

    /** Donde terminan los eventos de pedidos que el catálogo no pudo procesar. */
    @Bean
    NewTopic topicoDeDescartados(@Value("${capypedidos.topicos.pedidos}") String pedidos) {
        return TopicBuilder.name(pedidos + SUFIJO_DLT).partitions(1).replicas(1).build();
    }

    /**
     * Un mensaje que falla se reintenta con espera creciente (0,5 s, 1 s, 2 s, 4 s): sirve
     * para fallas pasajeras, como dos pedidos peleando por el mismo stock. Si sigue fallando,
     * va a la cola de descartados para revisarlo a mano, y no frena al resto de la partición.
     * Un mensaje mal formado no se reintenta: no se va a arreglar solo.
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
        manejador.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class);
        return manejador;
    }
}
