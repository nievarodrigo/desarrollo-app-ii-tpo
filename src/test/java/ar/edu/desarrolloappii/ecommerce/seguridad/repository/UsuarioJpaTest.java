package ar.edu.desarrolloappii.ecommerce.seguridad.repository;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Rol;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Usuario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.time.Instant;
import java.util.Map;
import java.util.function.Function;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** DEF-15: las cuentas viven en la base (migración V5) y sobreviven a un "reinicio" (EntityManager nuevo). */
class UsuarioJpaTest {
    static EntityManagerFactory fabrica;

    @BeforeAll
    static void esquema() {
        String url = "jdbc:h2:mem:usuarios;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").load().migrate();
        fabrica = Persistence.createEntityManagerFactory("gomarket-test",
                Map.of("jakarta.persistence.jdbc.url", url, "jakarta.persistence.jdbc.user", "sa", "jakarta.persistence.jdbc.password", ""));
    }

    @AfterAll
    static void cerrar() { fabrica.close(); }

    private static <T> T enTransaccion(Function<UsuarioJpa, T> trabajo) {
        EntityManager em = fabrica.createEntityManager();
        try {
            em.getTransaction().begin();
            T r = trabajo.apply(new UsuarioJpa(em));
            em.getTransaction().commit();
            return r;
        } finally {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
    }

    private static Usuario cuenta(String email) {
        return new Usuario("Ana", email, Rol.CLIENTE, "pbkdf2$600000$c2Fs$aGFzaA==", Instant.parse("2026-12-02T10:00:00Z"));
    }

    @Test
    void laCuentaSobreviveAUnReinicioYSeBuscaSinDistinguirMayusculas() {
        assertTrue(UsuarioJpaTest.<Boolean>enTransaccion(r -> r.guardarSiNoExiste(cuenta("Ana@Correo.com"))));
        Usuario leida = enTransaccion(r -> r.buscarPorEmail("  ANA@correo.com ").orElseThrow()); // otro EntityManager
        assertEquals("ana@correo.com", leida.email());
        assertEquals(Rol.CLIENTE, leida.rol());
        assertEquals("pbkdf2$600000$c2Fs$aGFzaA==", leida.claveHash());
    }

    @Test
    void unCorreoRepetidoNoPisaLaCuentaExistente() {
        assertTrue(UsuarioJpaTest.<Boolean>enTransaccion(r -> r.guardarSiNoExiste(cuenta("beto@correo.com"))));
        Usuario otra = new Usuario("Impostor", "beto@correo.com", Rol.ADMIN, "otro", Instant.now());
        assertFalse(UsuarioJpaTest.<Boolean>enTransaccion(r -> r.guardarSiNoExiste(otra)));
        Usuario guardada = enTransaccion(r -> r.buscarPorEmail("beto@correo.com").orElseThrow());
        assertEquals("Ana", guardada.nombre());
        assertEquals(Rol.CLIENTE, guardada.rol(), "nunca se escala a ADMIN por re-registro");
    }

    @Test
    void listarDevuelveLasCuentasYUnCorreoInexistenteEsVacio() {
        enTransaccion(r -> r.guardarSiNoExiste(cuenta("caro@correo.com")));
        assertTrue(enTransaccion(r -> r.listar()).stream().anyMatch(u -> u.email().equals("caro@correo.com")));
        assertTrue(enTransaccion(r -> r.buscarPorEmail("nadie@correo.com")).isEmpty());
        assertTrue(enTransaccion(r -> r.buscarPorEmail(null)).isEmpty());
    }
}
