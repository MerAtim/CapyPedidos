package com.meratim.capypedidos.catalogo.api;

import com.meratim.capypedidos.catalogo.aplicacion.CatalogoService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/productos")
class ProductoController {

    private final CatalogoService catalogo;

    ProductoController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    @PostMapping
    ResponseEntity<ProductoResponse> crear(@Valid @RequestBody CrearProductoRequest pedido, UriComponentsBuilder uri) {
        var producto = catalogo.crear(pedido.nombre(), pedido.descripcion(), pedido.precio(), pedido.stock());
        var ubicacion = uri.path("/api/productos/{id}").buildAndExpand(producto.id()).toUri();
        return ResponseEntity.created(ubicacion).body(ProductoResponse.desde(producto));
    }

    /**
     * Sin parámetros lista todo el catálogo. Con {@code ?ids=a,b,c} devuelve solo esos productos,
     * para que otro servicio resuelva varios en una sola llamada; los que no existen no aparecen.
     */
    @GetMapping
    List<ProductoResponse> listar(@RequestParam(required = false) Set<String> ids) {
        var productos = ids == null ? catalogo.listar() : catalogo.buscarPorIds(ids);
        return productos.stream().map(ProductoResponse::desde).toList();
    }

    @GetMapping("/{id}")
    ProductoResponse obtener(@PathVariable String id) {
        return ProductoResponse.desde(catalogo.obtener(id));
    }
}
