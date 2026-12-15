package com.meratim.capypedidos.catalogo.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductoTest {

    @Test
    void creaUnProductoValidoSinId() {
        var producto = Producto.nuevo("  Yerba  ", "1 kg", new BigDecimal("4500.50"), 10);

        assertThat(producto.id()).isNull();
        assertThat(producto.nombre()).isEqualTo("Yerba");
    }

    @Test
    void dejaUnSoloEspacioEntrePalabrasDelNombre() {
        var producto = Producto.nuevo("Yerba   mate \t orgánica", null, new BigDecimal("3900.00"), 1);

        assertThat(producto.nombre()).isEqualTo("Yerba mate orgánica");
    }

    @Test
    void rechazaUnPrecioCeroONegativo() {
        assertThatThrownBy(() -> Producto.nuevo("Yerba", null, BigDecimal.ZERO, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mayor que cero");
    }

    @Test
    void rechazaMasDeDosDecimales() {
        assertThatThrownBy(() -> Producto.nuevo("Yerba", null, new BigDecimal("10.999"), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaStockNegativo() {
        assertThatThrownBy(() -> Producto.nuevo("Yerba", null, BigDecimal.TEN, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stock");
    }

    @Test
    void rechazaNombreVacio() {
        assertThatThrownBy(() -> Producto.nuevo(" ", null, BigDecimal.TEN, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
