package com.meratim.capypedidos.pedidos.infraestructura.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Un evento esperando ser publicado en Kafka. */
@Entity
@Table(name = "outbox")
class EventoOutbox {

    /** Da el orden de publicación: dos eventos del mismo pedido salen en el orden en que ocurrieron. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long secuencia;

    @Column(name = "evento_id", nullable = false, unique = true)
    private UUID eventoId;

    @Column(nullable = false, length = 100)
    private String topico;

    @Column(nullable = false, length = 100)
    private String clave;

    @Column(nullable = false, length = 100)
    private String tipo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "publicado_en")
    private Instant publicadoEn;

    /** La traza del request que generó el evento, para continuarla al publicarlo. */
    @Column(name = "contexto_traza", length = 1000)
    private String contextoTraza;

    protected EventoOutbox() {
    }

    EventoOutbox(String topico, String clave, String tipo, String payload, Instant creadoEn,
            String contextoTraza) {
        this.eventoId = UUID.randomUUID();
        this.topico = topico;
        this.clave = clave;
        this.tipo = tipo;
        this.payload = payload;
        this.creadoEn = creadoEn;
        this.contextoTraza = contextoTraza;
    }

    void marcarPublicado(Instant cuando) {
        this.publicadoEn = cuando;
    }

    UUID eventoId() {
        return eventoId;
    }

    String topico() {
        return topico;
    }

    String clave() {
        return clave;
    }

    String tipo() {
        return tipo;
    }

    String payload() {
        return payload;
    }

    String contextoTraza() {
        return contextoTraza;
    }

    Instant publicadoEn() {
        return publicadoEn;
    }
}
