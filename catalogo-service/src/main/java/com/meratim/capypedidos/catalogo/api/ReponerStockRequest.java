package com.meratim.capypedidos.catalogo.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

record ReponerStockRequest(
        @Schema(description = "Unidades que se suman al stock", example = "20")
        @NotNull @Positive @Max(100_000) Integer cantidad) {
}
