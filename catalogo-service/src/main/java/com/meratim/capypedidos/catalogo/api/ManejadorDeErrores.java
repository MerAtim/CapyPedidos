package com.meratim.capypedidos.catalogo.api;

import com.meratim.capypedidos.catalogo.dominio.ProductoDuplicadoException;
import com.meratim.capypedidos.catalogo.dominio.ProductoNoEncontradoException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Traduce las excepciones del dominio a respuestas RFC 9457 (Problem Details). */
@RestControllerAdvice
class ManejadorDeErrores {

    @ExceptionHandler(ProductoNoEncontradoException.class)
    ProblemDetail noEncontrado(ProductoNoEncontradoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(ProductoDuplicadoException.class)
    ProblemDetail duplicado(ProductoDuplicadoException e) {
        var problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        // Con el id, la tienda puede ofrecer reponer el producto que ya existe, o reactivarlo.
        e.existente().ifPresent(existente -> {
            problema.setProperty("idExistente", existente.id());
            problema.setProperty("existenteDadoDeBaja", !existente.activo());
        });
        return problema;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail reglaDeNegocio(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
