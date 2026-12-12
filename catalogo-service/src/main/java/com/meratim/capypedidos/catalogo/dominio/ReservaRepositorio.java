package com.meratim.capypedidos.catalogo.dominio;

import java.util.Optional;
import java.util.UUID;

/** Puerto de salida para las reservas de stock. */
public interface ReservaRepositorio {

    Optional<Reserva> buscar(UUID pedidoId);

    void guardar(Reserva reserva);

    void actualizar(Reserva reserva);
}
