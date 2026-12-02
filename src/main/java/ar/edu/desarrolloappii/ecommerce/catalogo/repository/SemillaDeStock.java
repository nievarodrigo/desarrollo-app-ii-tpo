package ar.edu.desarrolloappii.ecommerce.catalogo.repository;

import ar.edu.desarrolloappii.ecommerce.catalogo.domain.Producto;
import jakarta.annotation.PostConstruct;
import jakarta.ejb.DependsOn;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.inject.Inject;
import java.util.logging.Logger;

/**
 * Al arrancar, después de las migraciones, registra el stock inicial de los productos del catálogo
 * semilla que todavía no tienen fila. No pisa lo existente: el stock vendido sobrevive a un reinicio.
 */
@Singleton
@Startup
@DependsOn("Migraciones")
public class SemillaDeStock {
    private static final Logger LOG = Logger.getLogger(SemillaDeStock.class.getName());

    @Inject ProductoRepository productos;
    @Inject InventarioJpa inventario;

    @PostConstruct
    void sembrar() {
        long nuevos = productos.buscarTodos().stream()
                .filter((Producto p) -> inventario.sembrarSiFalta(p.getId(), p.getStock()))
                .count();
        LOG.info("Stock inicial registrado para " + nuevos + " producto(s) nuevos.");
    }
}
