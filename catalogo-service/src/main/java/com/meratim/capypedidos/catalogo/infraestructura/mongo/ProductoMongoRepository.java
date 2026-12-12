package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

interface ProductoMongoRepository extends MongoRepository<ProductoDocumento, String> {
}
