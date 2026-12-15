package com.meratim.capypedidos.catalogo.api;

import com.meratim.capypedidos.catalogo.aplicacion.CatalogoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/productos")
@Tag(name = "Productos", description = "Alta y consulta del catálogo")
class ProductoController {

    private final CatalogoService catalogo;

    ProductoController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    @Operation(summary = "Crear un producto", description = "Solo para administradores. Devuelve el producto "
            + "creado y su URL en Location.")
    @SecurityRequirement(name = OpenApiConfig.KEYCLOAK)
    @ApiResponse(responseCode = "401", description = "Falta el token o no es válido", content = @Content)
    @ApiResponse(responseCode = "403", description = "El usuario no es administrador", content = @Content)
    @ApiResponse(responseCode = "201", description = "Producto creado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos: nombre vacío, precio no positivo o con más "
            + "de dos decimales, stock negativo",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Ya hay un producto con ese nombre, sin distinguir mayúsculas "
            + "ni acentos: se repone su stock en lugar de crear otro",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    ResponseEntity<ProductoResponse> crear(@Valid @RequestBody CrearProductoRequest pedido, UriComponentsBuilder uri) {
        var producto = catalogo.crear(pedido.nombre(), pedido.descripcion(), pedido.precio(), pedido.stock());
        var ubicacion = uri.path("/api/productos/{id}").buildAndExpand(producto.id()).toUri();
        return ResponseEntity.created(ubicacion).body(ProductoResponse.desde(producto));
    }

    @Operation(summary = "Reponer stock", description = "Solo para administradores. Suma unidades al stock de un "
            + "producto que ya existe y lo devuelve actualizado.")
    @SecurityRequirement(name = OpenApiConfig.KEYCLOAK)
    @ApiResponse(responseCode = "200", description = "Producto con el stock nuevo")
    @ApiResponse(responseCode = "400", description = "La cantidad no es un entero mayor que cero",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Falta el token o no es válido", content = @Content)
    @ApiResponse(responseCode = "403", description = "El usuario no es administrador", content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe un producto con ese id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/reposiciones")
    ProductoResponse reponer(@PathVariable String id, @Valid @RequestBody ReponerStockRequest reposicion) {
        return ProductoResponse.desde(catalogo.reponer(id, reposicion.cantidad()));
    }

    @Operation(summary = "Editar un producto", description = "Solo para administradores. Cambia nombre, "
            + "descripción y precio; el stock se repone aparte. Los pedidos ya hechos conservan su precio.")
    @SecurityRequirement(name = OpenApiConfig.KEYCLOAK)
    @ApiResponse(responseCode = "200", description = "Producto actualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Falta el token o no es válido", content = @Content)
    @ApiResponse(responseCode = "403", description = "El usuario no es administrador", content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe un producto con ese id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "El nombre nuevo es el de otro producto",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping("/{id}")
    ProductoResponse editar(@PathVariable String id, @Valid @RequestBody EditarProductoRequest datos) {
        return ProductoResponse.desde(catalogo.editar(id, datos.nombre(), datos.descripcion(), datos.precio()));
    }

    /** La baja es un recurso, como la cancelación de un pedido: un POST la crea y un DELETE la deshace. */
    @Operation(summary = "Dar de baja un producto", description = "Solo para administradores. Deja de "
            + "aparecer en el catálogo y no se puede comprar; los pedidos que ya lo tienen lo siguen mostrando.")
    @SecurityRequirement(name = OpenApiConfig.KEYCLOAK)
    @ApiResponse(responseCode = "200", description = "Producto dado de baja")
    @ApiResponse(responseCode = "401", description = "Falta el token o no es válido", content = @Content)
    @ApiResponse(responseCode = "403", description = "El usuario no es administrador", content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe un producto con ese id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/baja")
    ProductoResponse darDeBaja(@PathVariable String id) {
        return ProductoResponse.desde(catalogo.darDeBaja(id));
    }

    @Operation(summary = "Reactivar un producto", description = "Solo para administradores. Vuelve al catálogo.")
    @SecurityRequirement(name = OpenApiConfig.KEYCLOAK)
    @ApiResponse(responseCode = "200", description = "Producto reactivado")
    @ApiResponse(responseCode = "401", description = "Falta el token o no es válido", content = @Content)
    @ApiResponse(responseCode = "403", description = "El usuario no es administrador", content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe un producto con ese id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @DeleteMapping("/{id}/baja")
    ProductoResponse reactivar(@PathVariable String id) {
        return ProductoResponse.desde(catalogo.reactivar(id));
    }

    @Operation(summary = "Listar los productos dados de baja", description = "Solo para administradores.")
    @SecurityRequirement(name = OpenApiConfig.KEYCLOAK)
    @ApiResponse(responseCode = "200", description = "Productos dados de baja")
    @ApiResponse(responseCode = "401", description = "Falta el token o no es válido", content = @Content)
    @ApiResponse(responseCode = "403", description = "El usuario no es administrador", content = @Content)
    @GetMapping("/dados-de-baja")
    List<ProductoResponse> dadosDeBaja() {
        return catalogo.listarDadosDeBaja().stream().map(ProductoResponse::desde).toList();
    }

    /**
     * Sin parámetros lista todo el catálogo. Con {@code ?ids=a,b,c} devuelve solo esos productos,
     * para que otro servicio resuelva varios en una sola llamada; los que no existen no aparecen.
     */
    @Operation(summary = "Listar productos", description = "Sin parámetros devuelve el catálogo, sin los "
            + "productos dados de baja. Con ids, esos productos aunque estén dados de baja, para mostrar pedidos "
            + "viejos; los que no existen se omiten, sin error.")
    @ApiResponse(responseCode = "200", description = "Productos encontrados")
    @GetMapping
    List<ProductoResponse> listar(
            @Parameter(description = "Ids separados por coma",
                    example = "6b1cea1842aca02ffea3c804,6b1cea1842aca02ffea3c805")
            @RequestParam(required = false) Set<String> ids) {
        var productos = ids == null ? catalogo.listar() : catalogo.buscarPorIds(ids);
        return productos.stream().map(ProductoResponse::desde).toList();
    }

    @Operation(summary = "Obtener un producto")
    @ApiResponse(responseCode = "200", description = "El producto")
    @ApiResponse(responseCode = "404", description = "No existe un producto con ese id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    ProductoResponse obtener(@PathVariable String id) {
        return ProductoResponse.desde(catalogo.obtener(id));
    }
}
