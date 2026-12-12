package com.meratim.capypedidos.catalogo.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

record CrearProductoRequest(
        @Schema(example = "Yerba mate") @NotBlank @Size(max = 120) String nombre,
        @Schema(example = "1 kg, con palo") @Size(max = 500) String descripcion,
        @Schema(description = "En pesos, con hasta dos decimales", example = "4500.50")
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal precio,
        @Schema(example = "12") @NotNull @PositiveOrZero Integer stock) {
}
