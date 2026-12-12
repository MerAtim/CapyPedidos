package com.meratim.capypedidos.pedidos.infraestructura.outbox;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class KafkaConfig {

    /** Pedidos es el dueño de su tópico: lo crea con las particiones que necesita. */
    @Bean
    NewTopic topicoDePedidos(@Value("${capypedidos.topicos.pedidos}") String nombre) {
        return TopicBuilder.name(nombre).partitions(3).replicas(1).build();
    }
}
