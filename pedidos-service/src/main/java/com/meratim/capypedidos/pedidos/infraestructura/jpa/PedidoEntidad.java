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
import jakarta.persistence.Version;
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

    @Column(name = "cliente_id", nullable = false, length = 100)
    private String clienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPedido estado;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "motivo_rechazo", length = 1000)
    private String motivoRechazo;

    @Version
    private long version;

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
        entidad.clienteId = pedido.clienteId();
        entidad.estado = pedido.estado();
        entidad.creadoEn = pedido.creadoEn();
        entidad.motivoRechazo = pedido.motivoRechazo();
        entidad.items = new ArrayList<>(pedido.items().stream()
                .map(i -> new ItemPedidoEmbebido(i.productoId(), i.cantidad(), i.precioUnitario()))
                .toList());
        entidad.nuevo = true;
        return entidad;
    }

    /** Los ítems y la fecha no cambian nunca; lo que cambia de un pedido es su estado. */
    void actualizarEstado(Pedido pedido) {
        this.estado = pedido.estado();
        this.motivoRechazo = pedido.motivoRechazo();
    }

    Pedido aDominio() {
        return new Pedido(id, clienteId, estado, creadoEn,
                items.stream().map(i -> new ItemPedido(i.productoId(), i.cantidad(), i.precioUnitario())).toList(),
                motivoRechazo);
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
