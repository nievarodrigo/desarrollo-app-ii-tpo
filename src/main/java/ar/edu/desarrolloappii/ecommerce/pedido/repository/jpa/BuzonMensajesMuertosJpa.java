package ar.edu.desarrolloappii.ecommerce.pedido.repository.jpa;

import ar.edu.desarrolloappii.ecommerce.pedido.service.BuzonMensajesMuertos;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Buzón de la DLQ persistente (DEF-21). El MDB de la DLQ consume el mensaje de Artemis y lo registra acá
 * en la misma transacción: si el registro falla, el mensaje no se pierde (vuelve a la DLQ). Así, después
 * de un reinicio, el ADMIN sigue viendo los mensajes muertos y puede reprocesarlos.
 */
@Stateless
@jakarta.ejb.Local(BuzonMensajesMuertos.class)
public class BuzonMensajesMuertosJpa implements BuzonMensajesMuertos {
    @PersistenceContext(unitName = "gomarket")
    EntityManager em;

    public BuzonMensajesMuertosJpa() { }

    /** Para probar sin contenedor. */
    public BuzonMensajesMuertosJpa(EntityManager em) { this.em = em; }

    @Override
    public void registrar(String idMensaje, String colaOrigen, String cuerpo) {
        String id = idMensaje == null || idMensaje.isBlank() ? "sin-id-" + UUID.randomUUID() : idMensaje;
        if (em.find(MensajeMuertoEntity.class, id) != null) return; // reentrega de la misma DLQ: ya registrado
        MensajeMuertoEntity fila = new MensajeMuertoEntity();
        fila.idMensaje = id;
        fila.colaOrigen = colaOrigen;
        fila.recibido = Instant.now();
        fila.cuerpo = BuzonMensajesMuertos.recortar(cuerpo);
        fila.idPedido = BuzonMensajesMuertos.idPedidoDe(cuerpo);
        em.persist(fila);
    }

    @Override
    public List<MensajeMuerto> listar() {
        return em.createQuery("select m from MensajeMuertoEntity m order by m.recibido desc", MensajeMuertoEntity.class)
                .setMaxResults(CAPACIDAD).getResultStream().map(BuzonMensajesMuertosJpa::aDominio).toList();
    }

    @Override
    public Optional<MensajeMuerto> buscar(String idMensaje) {
        if (idMensaje == null) return Optional.empty();
        return Optional.ofNullable(em.find(MensajeMuertoEntity.class, idMensaje)).map(BuzonMensajesMuertosJpa::aDominio);
    }

    @Override
    public boolean quitar(String idMensaje) {
        if (idMensaje == null) return false;
        return em.createQuery("delete from MensajeMuertoEntity m where m.idMensaje = :id")
                .setParameter("id", idMensaje).executeUpdate() == 1;
    }

    private static MensajeMuerto aDominio(MensajeMuertoEntity f) {
        return new MensajeMuerto(f.idMensaje, f.colaOrigen, f.recibido, f.cuerpo, f.idPedido);
    }
}
