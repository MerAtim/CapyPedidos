package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import com.meratim.capypedidos.catalogo.dominio.Producto;
import com.meratim.capypedidos.catalogo.dominio.ProductoRepositorio;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** Adaptador: implementa el puerto del dominio con Spring Data MongoDB. */
@Repository
class ProductoRepositorioMongo implements ProductoRepositorio {

    private final ProductoMongoRepository mongo;

    ProductoRepositorioMongo(ProductoMongoRepository mongo) {
        this.mongo = mongo;
    }

    @Override
    public Producto guardar(Producto producto) {
        return mongo.save(ProductoDocumento.desde(producto)).aDominio();
    }

    @Override
    public Optional<Producto> buscarPorId(String id) {
        return mongo.findById(id).map(ProductoDocumento::aDominio);
    }

    @Override
    public List<Producto> listar() {
        return mongo.findAll().stream().map(ProductoDocumento::aDominio).toList();
    }

    @Override
    public List<Producto> buscarPorIds(Collection<String> ids) {
        return mongo.findAllById(ids).stream().map(ProductoDocumento::aDominio).toList();
    }
}
