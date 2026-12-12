package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;

/**
 * Habilita {@code @Transactional} sobre MongoDB. Spring Boot no lo registra solo, y las
 * transacciones necesitan que MongoDB corra como replica set.
 */
@Configuration(proxyBeanMethods = false)
class MongoConfig {

    @Bean
    MongoTransactionManager transactionManager(MongoDatabaseFactory baseDeDatos) {
        return new MongoTransactionManager(baseDeDatos);
    }
}
