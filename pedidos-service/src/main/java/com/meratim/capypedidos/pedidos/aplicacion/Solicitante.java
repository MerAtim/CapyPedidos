package com.meratim.capypedidos.pedidos.aplicacion;

import com.meratim.capypedidos.pedidos.dominio.Pedido;

/**
 * Quién le pide algo a la API: un cliente, que solo maneja sus propios pedidos, o un
 * administrador, que ve todos.
 *
 * @param clienteId el id del usuario en Keycloak (el {@code sub} de su token)
 */
public record Solicitante(String clienteId, boolean esAdministrador) {

    public Solicitante {
        if (clienteId == null || clienteId.isBlank()) {
            throw new IllegalArgumentException("El solicitante necesita un id");
        }
    }

    public static Solicitante cliente(String clienteId) {
        return new Solicitante(clienteId, false);
    }

    public static Solicitante administrador(String clienteId) {
        return new Solicitante(clienteId, true);
    }

    boolean puedeVer(Pedido pedido) {
        return esAdministrador || pedido.esDe(clienteId);
    }
}
