package ar.edu.desarrolloappii.ecommerce.catalogo.repository;

import java.util.Map;

/**
 * Puerto del stock disponible. El negocio (pedidos y catálogo) depende de esta interfaz, no de JPA.
 * {@link #reservar} es atómico: o descuenta toda la cantidad o no descuenta nada.
 */
public interface InventarioRepository {
    /** Stock disponible por producto (sólo los que tienen fila de stock). */
    Map<Long, Integer> disponibles();

    /** @return false si no alcanza el stock (no descuenta nada). */
    boolean reservar(long idProducto, int cantidad);

    /** Devuelve unidades (pedido cancelado). */
    void liberar(long idProducto, int cantidad);
}
