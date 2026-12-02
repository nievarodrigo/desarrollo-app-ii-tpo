package ar.edu.desarrolloappii.ecommerce.catalogo.repository;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Stock con JPA. La reserva es un UPDATE condicional ({@code where disponible >= :cantidad}): la base
 * serializa las dos compras concurrentes de la última unidad y sólo una actualiza la fila. Corre dentro
 * de la transacción del pedido, así que si el pedido hace rollback, la reserva también.
 */
@Stateless
@jakarta.ejb.Local(InventarioRepository.class) // vista por interfaz: PedidoService y CatalogoServiceImpl
@jakarta.ejb.LocalBean // vista sin interfaz: SemillaDeStock usa sembrarSiFalta
public class InventarioJpa implements InventarioRepository {
    @PersistenceContext(unitName = "gomarket")
    EntityManager em;

    public InventarioJpa() { }

    /** Para probar sin contenedor. */
    public InventarioJpa(EntityManager em) { this.em = em; }

    @Override
    public Map<Long, Integer> disponibles() {
        return em.createQuery("select s from StockEntity s", StockEntity.class).getResultStream()
                .collect(Collectors.toMap(s -> s.idProducto, s -> s.disponible));
    }

    @Override
    public boolean reservar(long idProducto, int cantidad) {
        if (cantidad <= 0) return false;
        return em.createQuery("update StockEntity s set s.disponible = s.disponible - :c "
                        + "where s.idProducto = :id and s.disponible >= :c")
                .setParameter("c", cantidad).setParameter("id", idProducto)
                .executeUpdate() == 1;
    }

    @Override
    public void liberar(long idProducto, int cantidad) {
        if (cantidad <= 0) return;
        em.createQuery("update StockEntity s set s.disponible = s.disponible + :c where s.idProducto = :id")
                .setParameter("c", cantidad).setParameter("id", idProducto)
                .executeUpdate();
    }

    /** Carga inicial: crea la fila si el producto todavía no tiene stock registrado (no pisa el existente). */
    public boolean sembrarSiFalta(long idProducto, int stockInicial) {
        if (em.find(StockEntity.class, idProducto) != null) return false;
        StockEntity fila = new StockEntity();
        fila.idProducto = idProducto;
        fila.disponible = Math.max(stockInicial, 0);
        em.persist(fila);
        return true;
    }
}
