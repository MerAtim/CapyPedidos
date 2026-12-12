package com.meratim.capypedidos.pedidos.aplicacion;

import java.math.BigDecimal;

/** Lo que pedidos necesita saber de un producto del catálogo, y nada más. */
public record ProductoCatalogo(String id, String nombre, BigDecimal precio, int stock) {
}
