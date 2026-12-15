package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Crea al arrancar el índice único por nombre, con la misma comparación que usa el catálogo para
 * detectar duplicados. Si la base ya tiene dos productos con el mismo nombre, MongoDB no puede
 * crearlo: el servicio arranca igual, avisa en el log y el chequeo del catálogo sigue frenando
 * las altas nuevas.
 */
@Component
class IndiceDeNombres implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IndiceDeNombres.class);

    private final MongoTemplate plantilla;

    IndiceDeNombres(MongoTemplate plantilla) {
        this.plantilla = plantilla;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        var indice = new Index().on("nombre", Sort.Direction.ASC).unique()
                .collation(ProductoRepositorioMongo.NOMBRES).named("nombre_unico");
        try {
            plantilla.indexOps(ProductoDocumento.class).createIndex(indice);
        } catch (DataAccessException e) {
            log.warn("No se pudo crear el índice único de nombres: hay productos repetidos en la base. "
                    + "Las altas nuevas igual se controlan. Detalle: {}", e.getMessage());
        }
    }
}
