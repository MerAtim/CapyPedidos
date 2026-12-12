package com.meratim.capypedidos.catalogo.infraestructura.mongo;

import com.meratim.capypedidos.catalogo.dominio.Reserva;
import com.meratim.capypedidos.catalogo.dominio.ReservaRepositorio;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class ReservaRepositorioMongo implements ReservaRepositorio {

    private final ReservaMongoRepository mongo;

    ReservaRepositorioMongo(ReservaMongoRepository mongo) {
        this.mongo = mongo;
    }

    @Override
    public Optional<Reserva> buscar(UUID pedidoId) {
        return mongo.findById(pedidoId.toString()).map(ReservaDocumento::aDominio);
    }

    /** {@code insert} y no {@code save}: si ya existe, falla en vez de pisar la reserva anterior. */
    @Override
    public void guardar(Reserva reserva) {
        mongo.insert(ReservaDocumento.desde(reserva));
    }

    @Override
    public void actualizar(Reserva reserva) {
        mongo.save(ReservaDocumento.desde(reserva));
    }
}
