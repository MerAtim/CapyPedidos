package com.meratim.capypedidos.catalogo.aplicacion;

import com.meratim.capypedidos.catalogo.dominio.Producto;
import com.meratim.capypedidos.catalogo.dominio.ProductoDuplicadoException;
import com.meratim.capypedidos.catalogo.dominio.ProductoNoEncontradoException;
import com.meratim.capypedidos.catalogo.dominio.ProductoRepositorio;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;

/** Casos de uso del catálogo. */
@Service
public class CatalogoService {

    private final ProductoRepositorio repositorio;

    public CatalogoService(ProductoRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * No crea un producto con el nombre de otro: el catálogo tendría dos tarjetas para lo mismo, con
     * el stock repartido. El índice único de la base cubre el caso de dos altas simultáneas.
     */
    public Producto crear(String nombre, String descripcion, BigDecimal precio, int stock) {
        var producto = Producto.nuevo(nombre, descripcion, precio, stock);
        repositorio.buscarPorNombre(producto.nombre()).ifPresent(existente -> {
            throw new ProductoDuplicadoException(existente);
        });
        return repositorio.guardar(producto);
    }

    /** Suma unidades a un producto que ya existe, por ejemplo cuando llega mercadería. */
    public Producto reponer(String id, int cantidad) {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad a reponer debe ser mayor que cero");
        }
        return repositorio.reponerStock(id, cantidad).orElseThrow(() -> new ProductoNoEncontradoException(id));
    }

    public List<Producto> listar() {
        return repositorio.listar();
    }

    public List<Producto> buscarPorIds(Collection<String> ids) {
        return repositorio.buscarPorIds(ids);
    }

    public Producto obtener(String id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new ProductoNoEncontradoException(id));
    }
}
