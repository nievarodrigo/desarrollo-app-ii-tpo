package ar.edu.desarrolloappii.ecommerce.catalogo.repository;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Function;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** DEF-16: el stock vive en la base (V6) y se descuenta de forma atómica, aun con compras simultáneas. */
class InventarioJpaTest {
    static EntityManagerFactory fabrica;

    @BeforeAll
    static void esquema() {
        String url = "jdbc:h2:mem:stock;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000";
        Flyway.configure().dataSource(url, "sa", "").load().migrate();
        fabrica = Persistence.createEntityManagerFactory("gomarket-test",
                Map.of("jakarta.persistence.jdbc.url", url, "jakarta.persistence.jdbc.user", "sa", "jakarta.persistence.jdbc.password", ""));
    }

    @AfterAll
    static void cerrar() { fabrica.close(); }

    private static <T> T tx(Function<InventarioJpa, T> trabajo) {
        EntityManager em = fabrica.createEntityManager();
        try {
            em.getTransaction().begin();
            T r = trabajo.apply(new InventarioJpa(em));
            em.getTransaction().commit();
            return r;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    @Test
    void reservaDescuentaYUnaCantidadMayorAlStockNoDescuentaNada() {
        assertTrue(InventarioJpaTest.<Boolean>tx(i -> i.sembrarSiFalta(1, 5)));
        assertTrue(InventarioJpaTest.<Boolean>tx(i -> i.reservar(1, 3)));
        assertEquals(2, tx(i -> i.disponibles()).get(1L));
        assertFalse(InventarioJpaTest.<Boolean>tx(i -> i.reservar(1, 3)), "pide 3 y quedan 2");
        assertEquals(2, tx(i -> i.disponibles()).get(1L), "no descontó nada");
        assertTrue(InventarioJpaTest.<Boolean>tx(i -> i.reservar(1, 2)), "el stock justo alcanza");
        assertEquals(0, tx(i -> i.disponibles()).get(1L));
        assertFalse(InventarioJpaTest.<Boolean>tx(i -> i.reservar(1, 0)));
        assertFalse(InventarioJpaTest.<Boolean>tx(i -> i.reservar(999, 1)), "producto sin fila de stock");
    }

    @Test
    void liberarDevuelveYLaSemillaNoPisaElStockExistente() {
        tx(i -> i.sembrarSiFalta(2, 4));
        tx(i -> i.reservar(2, 4));
        assertFalse(InventarioJpaTest.<Boolean>tx(i -> i.sembrarSiFalta(2, 4)), "un reinicio no repone el stock vendido");
        tx(i -> { i.liberar(2, 3); return null; });
        assertEquals(3, tx(i -> i.disponibles()).get(2L));
    }

    @Test
    void unRollbackDelPedidoTambienDeshaceLaReserva() {
        tx(i -> i.sembrarSiFalta(3, 1));
        EntityManager em = fabrica.createEntityManager();
        em.getTransaction().begin();
        assertTrue(new InventarioJpa(em).reservar(3, 1));
        em.getTransaction().rollback(); // p. ej. falló otro ítem del mismo pedido
        em.close();
        assertEquals(1, tx(i -> i.disponibles()).get(3L));
    }

    @Test
    void dosComprasSimultaneasDeLaUltimaUnidadSoloUnaGana() throws Exception {
        tx(i -> i.sembrarSiFalta(4, 1));
        CountDownLatch largada = new CountDownLatch(1);
        Callable<Boolean> compra = () -> {
            largada.await();
            try { return tx(i -> i.reservar(4, 1)); } catch (RuntimeException bloqueoOCheck) { return false; }
        };
        var hilos = Executors.newFixedThreadPool(2);
        try {
            List<java.util.concurrent.Future<Boolean>> r = new ArrayList<>(List.of(hilos.submit(compra), hilos.submit(compra)));
            largada.countDown();
            long ganadoras = 0;
            for (var f : r) if (f.get()) ganadoras++;
            assertEquals(1, ganadoras, "sólo una compra se lleva la última unidad");
            assertEquals(0, tx(i -> i.disponibles()).get(4L), "nunca queda negativo");
        } finally {
            hilos.shutdownNow();
        }
    }
}
