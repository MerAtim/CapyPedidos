package com.meratim.capypedidos.pedidos.api;

import com.meratim.capypedidos.pedidos.aplicacion.CatalogoNoDisponibleException;
import com.meratim.capypedidos.pedidos.aplicacion.ProductosInexistentesException;
import com.meratim.capypedidos.pedidos.aplicacion.ProductosNoDisponiblesException;
import com.meratim.capypedidos.pedidos.aplicacion.StockInsuficienteException;
import com.meratim.capypedidos.pedidos.dominio.PedidoNoEncontradoException;
import com.meratim.capypedidos.pedidos.dominio.TransicionInvalidaException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Traduce las excepciones a respuestas RFC 9457 (Problem Details). */
@RestControllerAdvice
class ManejadorDeErrores {

    @ExceptionHandler(PedidoNoEncontradoException.class)
    ProblemDetail noEncontrado(PedidoNoEncontradoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(ProductosInexistentesException.class)
    ProblemDetail productosInexistentes(ProductosInexistentesException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    @ExceptionHandler(ProductosNoDisponiblesException.class)
    ProblemDetail productosNoDisponibles(ProductosNoDisponiblesException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    @ExceptionHandler(StockInsuficienteException.class)
    ProblemDetail stockInsuficiente(StockInsuficienteException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** El pedido existe pero su estado actual no permite la operación. */
    @ExceptionHandler(TransicionInvalidaException.class)
    ProblemDetail transicionInvalida(TransicionInvalidaException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** El problema no es del pedido sino de una dependencia: 503 para que el cliente reintente más tarde. */
    @ExceptionHandler(CatalogoNoDisponibleException.class)
    ProblemDetail catalogoNoDisponible(CatalogoNoDisponibleException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail reglaDeNegocio(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
