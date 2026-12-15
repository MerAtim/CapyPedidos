package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import com.meratim.capypedidos.catalogo.dominio.Producto;
import com.meratim.capypedidos.catalogo.dominio.ProductoDuplicadoException;
import com.meratim.capypedidos.catalogo.dominio.ProductoRepositorio;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

/** Adaptador: implementa el puerto del dominio con Spring Data MongoDB. */
@Repository
class ProductoRepositorioMongo implements ProductoRepositorio {

    private final ProductoMongoRepository mongo;
    private final MongoTemplate plantilla;

    ProductoRepositorioMongo(ProductoMongoRepository mongo, MongoTemplate plantilla) {
        this.mongo = mongo;
        this.plantilla = plantilla;
    }

    /**
     * Compara nombres en español sin distinguir mayúsculas ni acentos. El índice único usa la misma,
     * así que la consulta y la restricción opinan igual sobre qué nombres son iguales.
     */
    static final Collation NOMBRES = Collation.of("es").strength(Collation.ComparisonLevel.primary());

    @Override
    public Producto guardar(Producto producto) {
        try {
            return mongo.save(ProductoDocumento.desde(producto)).aDominio();
        } catch (DuplicateKeyException e) {
            // Otra alta con el mismo nombre ganó por milisegundos: el índice único la frenó.
            throw new ProductoDuplicadoException(producto.nombre());
        }
    }

    @Override
    public Optional<Producto> buscarPorNombre(String nombre) {
        var documento = plantilla.findOne(Query.query(Criteria.where("nombre").is(nombre)).collation(NOMBRES),
                ProductoDocumento.class);
        return Optional.ofNullable(documento).map(ProductoDocumento::aDominio);
    }

    @Override
    public Optional<Producto> reponerStock(String id, int cantidad) {
        var actualizado = plantilla.findAndModify(Query.query(Criteria.where("_id").is(id)),
                new Update().inc("stock", cantidad), FindAndModifyOptions.options().returnNew(true),
                ProductoDocumento.class);
        return Optional.ofNullable(actualizado).map(ProductoDocumento::aDominio);
    }

    @Override
    public Optional<Producto> buscarPorId(String id) {
        return mongo.findById(id).map(ProductoDocumento::aDominio);
    }

    /** Los productos guardados antes de que existiera la baja no tienen el campo: están activos. */
    private static Criteria activos() {
        return Criteria.where("activo").ne(false);
    }

    @Override
    public List<Producto> listarActivos() {
        return plantilla.find(Query.query(activos()), ProductoDocumento.class).stream()
                .map(ProductoDocumento::aDominio).toList();
    }

    @Override
    public List<Producto> listarDadosDeBaja() {
        return plantilla.find(Query.query(Criteria.where("activo").is(false)), ProductoDocumento.class).stream()
                .map(ProductoDocumento::aDominio).toList();
    }

    @Override
    public Optional<Producto> actualizarSinTocarStock(Producto producto) {
        var datos = new Update().set("nombre", producto.nombre()).set("descripcion", producto.descripcion())
                .set("precio", producto.precio()).set("activo", producto.activo());
        try {
            var actualizado = plantilla.findAndModify(Query.query(Criteria.where("_id").is(producto.id())), datos,
                    FindAndModifyOptions.options().returnNew(true), ProductoDocumento.class);
            return Optional.ofNullable(actualizado).map(ProductoDocumento::aDominio);
        } catch (DuplicateKeyException e) {
            throw new ProductoDuplicadoException(producto.nombre());
        }
    }

    @Override
    public List<Producto> buscarPorIds(Collection<String> ids) {
        return mongo.findAllById(ids).stream().map(ProductoDocumento::aDominio).toList();
    }

    /** El filtro {@code stock >= cantidad} y el descuento van en la misma operación de MongoDB. */
    @Override
    public boolean descontarStock(String id, int cantidad) {
        var conStockSuficiente = Query.query(Criteria.where("_id").is(id).and("stock").gte(cantidad)
                .andOperator(activos()));
        var resultado = plantilla.updateFirst(conStockSuficiente, new Update().inc("stock", -cantidad),
                ProductoDocumento.class);
        return resultado.getModifiedCount() == 1;
    }

    @Override
    public boolean devolverStock(String id, int cantidad) {
        var resultado = plantilla.updateFirst(Query.query(Criteria.where("_id").is(id)),
                new Update().inc("stock", cantidad), ProductoDocumento.class);
        return resultado.getModifiedCount() == 1;
    }
}
