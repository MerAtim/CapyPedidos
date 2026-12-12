package com.meratim.capypedidos.pedidos.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

record CrearPedidoRequest(@Schema(description = "Entre 1 y 50 ítems, sin productos repetidos")
        @NotEmpty @Size(max = 50) List<@Valid Item> items) {

    record Item(@Schema(example = "6b1cea1842aca02ffea3c804") @NotBlank @Size(max = 64) String productoId,
            @Schema(example = "2") @NotNull @Positive Integer cantidad) {
    }
}
