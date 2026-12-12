package com.meratim.capypedidos.catalogo.infraestructura.mensajeria;

import java.util.List;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Limit;
import org.springframework.data.mongodb.repository.MongoRepository;

interface OutboxMongoRepository extends MongoRepository<EventoOutboxDocumento, ObjectId> {

    List<EventoOutboxDocumento> findByPublicadoEnIsNullOrderByIdAsc(Limit limite);
}
