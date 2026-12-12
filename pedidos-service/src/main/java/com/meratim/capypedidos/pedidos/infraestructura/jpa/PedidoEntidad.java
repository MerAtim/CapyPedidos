package com.meratim.capypedidos.pedidos.infraestructura.jpa;

import com.meratim.capypedidos.pedidos.dominio.EstadoPedido;
import com.meratim.capypedidos.pedidos.dominio.ItemPedido;
import com.meratim.capypedidos.pedidos.dominio.Pedido;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** Cómo se guarda un pedido en PostgreSQL. Separado del dominio a propósito. */
@Entity
@Table(name = "pedidos")
class PedidoEntidad implements Persistable<UUID> {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPedido estado;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "items_pedido", joinColumns = @JoinColumn(name = "pedido_id"))
    private List<ItemPedidoEmbebido> items = new ArrayList<>();

    /** El id lo genera el dominio: sin esto, save() haría un SELECT antes de cada INSERT. */
    @Transient
    private boolean nuevo;

    protected PedidoEntidad() {
    }

    static PedidoEntidad nueva(Pedido pedido) {
        var entidad = new PedidoEntidad();
        entidad.id = pedido.id();
        entidad.estado = pedido.estado();
        entidad.creadoEn = pedido.creadoEn();
        entidad.items = new ArrayList<>(pedido.items().stream()
                .map(i -> new ItemPedidoEmbebido(i.productoId(), i.cantidad(), i.precioUnitario()))
                .toList());
        entidad.nuevo = true;
        return entidad;
    }

    Pedido aDominio() {
        return new Pedido(id, estado, creadoEn,
                items.stream().map(i -> new ItemPedido(i.productoId(), i.cantidad(), i.precioUnitario())).toList());
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return nuevo;
    }
}
