package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

interface ReservaMongoRepository extends MongoRepository<ReservaDocumento, String> {
}
