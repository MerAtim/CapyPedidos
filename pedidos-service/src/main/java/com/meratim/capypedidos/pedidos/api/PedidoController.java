package com.meratim.capypedidos.pedidos.api;

import com.meratim.capypedidos.pedidos.aplicacion.PedidoService;
import com.meratim.capypedidos.pedidos.aplicacion.LineaSolicitada;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/pedidos")
class PedidoController {

    private final PedidoService pedidos;

    PedidoController(PedidoService pedidos) {
        this.pedidos = pedidos;
    }

    @PostMapping
    ResponseEntity<PedidoResponse> crear(@Valid @RequestBody CrearPedidoRequest solicitud, UriComponentsBuilder uri) {
        var lineas = solicitud.items().stream()
                .map(i -> new LineaSolicitada(i.productoId(), i.cantidad()))
                .toList();
        var pedido = pedidos.crear(lineas);
        var ubicacion = uri.path("/api/pedidos/{id}").buildAndExpand(pedido.id()).toUri();
        return ResponseEntity.created(ubicacion).body(PedidoResponse.desde(pedido));
    }

    @GetMapping
    List<PedidoResponse> listar() {
        return pedidos.listar().stream().map(PedidoResponse::desde).toList();
    }

    @GetMapping("/{id}")
    PedidoResponse obtener(@PathVariable UUID id) {
        return PedidoResponse.desde(pedidos.obtener(id));
    }

    /** La cancelación es un recurso: un POST la crea, en vez de un PATCH que edite el estado a mano. */
    @PostMapping("/{id}/cancelacion")
    PedidoResponse cancelar(@PathVariable UUID id) {
        return PedidoResponse.desde(pedidos.cancelar(id));
    }
}
