package ar.edu.desarrolloappii.ecommerce.seguridad.service;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.seguridad.domain.DemasiadosIntentosException;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.NoAutenticadoException;
import ar.edu.desarrolloappii.ecommerce.seguridad.repository.UsuarioEnMemoria;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * SEC-03 sin convertirse en denegación de servicio: el bloqueo es por correo + IP (un atacante desde otra
 * máquina no deja afuera al dueño) y hay un tope por IP para quien prueba muchas cuentas.
 */
class BloqueoPorIpTest {
    private static final PasswordHasher HASHER = new PasswordHasher();
    private AuthService auth;

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-12-04T09:00:00Z"), ZoneOffset.UTC);
        JwtService jwt = new JwtService("clave-de-pruebas-con-mas-de-32-bytes!!".getBytes(StandardCharsets.UTF_8), Duration.ofMinutes(15), reloj);
        auth = new AuthService(new UsuarioEnMemoria(HASHER), HASHER, jwt, reloj);
    }

    private void fallar(String email, String ip, int veces) {
        for (int i = 0; i < veces; i++) assertThrows(NoAutenticadoException.class, () -> auth.ingresar(email, "mal", ip));
    }

    @Test
    void cincoFallosDesdeUnaIpBloqueanEsaCuentaDesdeEsaIp() {
        fallar("admin@gomarket.com.ar", "10.0.0.66", 5);
        DemasiadosIntentosException e = assertThrows(DemasiadosIntentosException.class,
                () -> auth.ingresar("admin@gomarket.com.ar", "admin123", "10.0.0.66"));
        assertEquals(429, e.status());
    }

    @Test
    void unAtacanteDesdeOtraIpNoDejaAfueraAlDuenioDeLaCuenta() {
        fallar("admin@gomarket.com.ar", "10.0.0.66", 5);
        assertNotNull(auth.ingresar("admin@gomarket.com.ar", "admin123", "192.168.1.10").token(), "el admin real entra desde su máquina");
    }

    @Test
    void probarMuchasCuentasDesdeLaMismaIpSeCortaPorIp() {
        for (int i = 0; i < AuthService.FALLOS_POR_IP; i++) {
            String email = "victima" + i + "@correo.com";
            assertThrows(NoAutenticadoException.class, () -> auth.ingresar(email, "mal", "10.0.0.99"));
        }
        assertThrows(DemasiadosIntentosException.class, () -> auth.ingresar("cliente@gomarket.com.ar", "cliente123", "10.0.0.99"),
                "la IP quedó bloqueada aunque nunca falló dos veces la misma cuenta");
        assertNotNull(auth.ingresar("cliente@gomarket.com.ar", "cliente123", "10.0.0.1").token(), "otras IP no se ven afectadas");
    }

    @Test
    void sinIpConocidaElBloqueoEsPorCorreo() {
        fallar("cliente@gomarket.com.ar", null, 5);
        assertThrows(DemasiadosIntentosException.class, () -> auth.ingresar("cliente@gomarket.com.ar", "cliente123"));
    }
}
