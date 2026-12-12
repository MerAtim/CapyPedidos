package com.meratim.capypedidos.pedidos.api;

import com.meratim.capypedidos.pedidos.aplicacion.PedidoService;
import com.meratim.capypedidos.pedidos.aplicacion.LineaSolicitada;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ProblemDetail;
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
@Tag(name = "Pedidos", description = "Creación, consulta y cancelación de pedidos")
class PedidoController {

    private final PedidoService pedidos;

    PedidoController(PedidoService pedidos) {
        this.pedidos = pedidos;
    }

    @Operation(summary = "Crear un pedido", description = "Toma precio y stock del catálogo y crea el pedido "
            + "PENDIENTE. La reserva real del stock ocurre después, por eventos; consultá el pedido para ver "
            + "si quedó CONFIRMADO o RECHAZADO.")
    @ApiResponse(responseCode = "201", description = "Pedido creado, pendiente de la reserva de stock")
    @ApiResponse(responseCode = "400", description = "Pedido vacío, cantidad no positiva o producto repetido",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "No alcanza el stock de algún producto",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Algún producto no existe en el catálogo",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "El catálogo no responde; reintentar más tarde",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    ResponseEntity<PedidoResponse> crear(@Valid @RequestBody CrearPedidoRequest solicitud, UriComponentsBuilder uri) {
        var lineas = solicitud.items().stream()
                .map(i -> new LineaSolicitada(i.productoId(), i.cantidad()))
                .toList();
        var pedido = pedidos.crear(lineas);
        var ubicacion = uri.path("/api/pedidos/{id}").buildAndExpand(pedido.id()).toUri();
        return ResponseEntity.created(ubicacion).body(PedidoResponse.desde(pedido));
    }

    @Operation(summary = "Listar pedidos")
    @GetMapping
    List<PedidoResponse> listar() {
        return pedidos.listar().stream().map(PedidoResponse::desde).toList();
    }

    @Operation(summary = "Obtener un pedido", description = "Muestra el estado actual y, si fue rechazado, el motivo.")
    @ApiResponse(responseCode = "200", description = "El pedido")
    @ApiResponse(responseCode = "404", description = "No existe un pedido con ese id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    PedidoResponse obtener(@PathVariable UUID id) {
        return PedidoResponse.desde(pedidos.obtener(id));
    }

    /** La cancelación es un recurso: un POST la crea, en vez de un PATCH que edite el estado a mano. */
    @Operation(summary = "Cancelar un pedido", description = "Se puede cancelar un pedido PENDIENTE o "
            + "CONFIRMADO. Si el catálogo había reservado stock, lo devuelve al recibir el evento PedidoCancelado.")
    @ApiResponse(responseCode = "200", description = "Pedido cancelado")
    @ApiResponse(responseCode = "404", description = "No existe un pedido con ese id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "El pedido ya está RECHAZADO o CANCELADO",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/cancelacion")
    PedidoResponse cancelar(@PathVariable UUID id) {
        return PedidoResponse.desde(pedidos.cancelar(id));
    }
}
