package com.meratim.capypedidos.pedidos.infraestructura.outbox;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface OutboxRepository extends JpaRepository<EventoOutbox, Long> {

    /**
     * Toma un lote de pendientes en orden y los bloquea. {@code SKIP LOCKED} deja que varias
     * instancias de pedidos publiquen a la vez sin pisarse: cada una se lleva filas distintas.
     */
    @Query(value = """
            SELECT * FROM outbox
            WHERE publicado_en IS NULL
            ORDER BY secuencia
            LIMIT :limite
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<EventoOutbox> tomarPendientes(@Param("limite") int limite);
}
