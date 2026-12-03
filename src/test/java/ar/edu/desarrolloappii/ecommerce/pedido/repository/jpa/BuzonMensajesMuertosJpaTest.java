package ar.edu.desarrolloappii.ecommerce.pedido.repository.jpa;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.SolicitudPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.repository.PedidoEnMemoria;
import ar.edu.desarrolloappii.ecommerce.pedido.service.BuzonMensajesMuertos;
import ar.edu.desarrolloappii.ecommerce.pedido.service.PublicadorPedidos;
import ar.edu.desarrolloappii.ecommerce.pedido.service.ReprocesoDlq;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * DEF-21: el buzón de la DLQ vive en la base (V7). Cada operación usa un EntityManager nuevo, como un
 * servidor reiniciado: lo que registró el MDB antes del reinicio se sigue viendo y se puede reprocesar.
 */
class BuzonMensajesMuertosJpaTest {
    private static final String ID_PEDIDO = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    static EntityManagerFactory fabrica;

    @BeforeAll
    static void esquema() {
        String url = "jdbc:h2:mem:dlq;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").load().migrate();
        fabrica = Persistence.createEntityManagerFactory("gomarket-test",
                Map.of("jakarta.persistence.jdbc.url", url, "jakarta.persistence.jdbc.user", "sa", "jakarta.persistence.jdbc.password", ""));
    }

    @AfterAll
    static void cerrar() { fabrica.close(); }

    @BeforeEach
    void vaciar() {
        tx(b -> { b.listar().forEach(m -> b.quitar(m.idMensaje())); return null; });
    }

    private static <T> T tx(Function<BuzonMensajesMuertos, T> trabajo) {
        EntityManager em = fabrica.createEntityManager();
        try {
            em.getTransaction().begin();
            T r = trabajo.apply(new BuzonMensajesMuertosJpa(em));
            em.getTransaction().commit();
            return r;
        } finally {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
    }

    @Test
    void elRegistroSobreviveAlReinicioYSePuedeReprocesar() {
        tx(b -> { b.registrar("m-1", "jms.queue.ProcesarPedidoQueue", "{\"cliente\":\"ana@x.com\",\"id\":\"" + ID_PEDIDO + "\"}"); return null; });

        // «reinicio»: otro EntityManager, nada en memoria
        var muerto = tx(b -> b.buscar("m-1")).orElseThrow();
        assertEquals(ID_PEDIDO, muerto.idPedido());
        assertEquals("jms.queue.ProcesarPedidoQueue", muerto.colaOrigen());
        assertEquals(1, tx(BuzonMensajesMuertos::listar).size());

        PedidoEnMemoria pedidos = new PedidoEnMemoria();
        pedidos.guardar(new Pedido(ID_PEDIDO, "PENDIENTE", List.of(new SolicitudPedido.Item(1, 1)), BigDecimal.TEN, "ana@x.com"));
        List<Pedido> publicados = new ArrayList<>();
        PublicadorPedidos publicador = new PublicadorPedidos() {
            @Override public void publicar(Pedido p) { publicados.add(p); }
            @Override public void publicar(Pedido p, String id) { publicados.add(p); }
        };
        Pedido reprocesado = tx(b -> new ReprocesoDlq(b, pedidos, publicador).reprocesar("m-1"));

        assertEquals(ID_PEDIDO, reprocesado.getId());
        assertEquals(1, publicados.size(), "el pedido se republica a la cola");
        assertTrue(tx(b -> b.buscar("m-1")).isEmpty(), "y sale del buzón: no se reprocesa dos veces");
    }

    @Test
    void unaReentregaDeLaDlqNoDuplicaYUnMensajeSinIdIgualQuedaRegistrado() {
        tx(b -> { b.registrar("m-2", null, "{}"); b.registrar("m-2", null, "{}"); return null; });
        tx(b -> { b.registrar(null, null, "basura"); return null; });
        var todos = tx(BuzonMensajesMuertos::listar);
        assertEquals(2, todos.size());
        assertTrue(todos.stream().anyMatch(m -> m.idMensaje().startsWith("sin-id-") && m.idPedido() == null));
    }

    @Test
    void elCuerpoSeRecortaPeroElIdDelPedidoSeConserva() {
        String largo = "{\"id\":\"" + ID_PEDIDO + "\",\"relleno\":\"" + "x".repeat(5000) + "\"}";
        tx(b -> { b.registrar("m-3", "q", largo); return null; });
        var muerto = tx(b -> b.buscar("m-3")).orElseThrow();
        assertTrue(muerto.cuerpo().length() <= BuzonMensajesMuertos.LARGO_MAXIMO_CUERPO + 1);
        assertEquals(ID_PEDIDO, muerto.idPedido());
        boolean quitado = tx(b -> b.quitar("no-existe"));
        assertFalse(quitado);
    }
}
