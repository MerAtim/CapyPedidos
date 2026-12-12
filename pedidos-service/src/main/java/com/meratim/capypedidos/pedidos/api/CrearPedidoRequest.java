package com.meratim.capypedidos.pedidos.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

record CrearPedidoRequest(@NotEmpty @Size(max = 50) List<@Valid Item> items) {

    record Item(@NotBlank @Size(max = 64) String productoId, @NotNull @Positive Integer cantidad) {
    }
}
