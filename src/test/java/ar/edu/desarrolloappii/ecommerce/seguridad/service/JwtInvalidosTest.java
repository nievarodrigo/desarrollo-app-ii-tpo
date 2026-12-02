package ar.edu.desarrolloappii.ecommerce.seguridad.service;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Identidad;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.NoAutenticadoException;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Rol;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Eje D de los criterios de testing: JWT vencido, con firma alterada, con alg=none o de otro
 * emisor → 401 en todos los casos. Acá se prueba la regla; NoAutenticadoException se mapea a 401.
 */
class JwtInvalidosTest {
    private static final byte[] CLAVE = "una-clave-de-prueba-de-32-bytes-o-mas!".getBytes(StandardCharsets.UTF_8);
    private static final Instant AHORA = Instant.parse("2026-12-04T09:00:00Z");
    private final JwtService jwt = new JwtService(CLAVE, Duration.ofMinutes(15), Clock.fixed(AHORA, ZoneOffset.UTC));

    private static String b64(String t) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(t.getBytes(StandardCharsets.UTF_8));
    }

    private static void es401(Runnable r) {
        NoAutenticadoException e = assertThrows(NoAutenticadoException.class, r::run);
        assertEquals(401, e.status());
    }

    @ParameterizedTest(name = "token malformado «{0}» → 401")
    @ValueSource(strings = {"", "abc", "a.b", "a.b.c.d", "...", "%%%.###.!!!"})
    void tokensMalformados(String token) {
        es401(() -> jwt.verificar(token));
    }

    @Test
    void algNoneSinFirmaSeRechaza() {
        String cabecera = b64("{\"alg\":\"none\",\"typ\":\"JWT\"}");
        String payload = b64("{\"iss\":\"gomarket\",\"sub\":\"x@x.com\",\"rol\":\"ADMIN\",\"iat\":0,\"exp\":99999999999}");
        es401(() -> jwt.verificar(cabecera + "." + payload + "."));
    }

    @Test
    void firmadoConOtraClaveSeRechaza() {
        JwtService otro = new JwtService("otra-clave-distinta-de-32-bytes-o-mas!!".getBytes(StandardCharsets.UTF_8),
                Duration.ofMinutes(15), Clock.fixed(AHORA, ZoneOffset.UTC));
        es401(() -> jwt.verificar(otro.emitir(new Identidad("ana@x.com", Rol.ADMIN))));
    }

    @Test
    void deOtroEmisorSeRechazaAunqueLaFirmaSeaValida() throws Exception {
        String cabecera = jwt.emitir(new Identidad("a@x.com", Rol.CLIENTE)).split("\\.")[0];
        String payload = b64("{\"iss\":\"otro-sistema\",\"sub\":\"a@x.com\",\"rol\":\"CLIENTE\",\"iat\":0,\"exp\":99999999999}");
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(CLAVE, "HmacSHA256"));
        String firma = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal((cabecera + "." + payload).getBytes(StandardCharsets.UTF_8)));
        es401(() -> jwt.verificar(cabecera + "." + payload + "." + firma));
    }

    @Test
    void conRolDesconocidoOCamposFaltantesSeRechaza() throws Exception {
        String cabecera = jwt.emitir(new Identidad("a@x.com", Rol.CLIENTE)).split("\\.")[0];
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(CLAVE, "HmacSHA256"));
        for (String json : new String[] {
                "{\"iss\":\"gomarket\",\"sub\":\"a@x.com\",\"rol\":\"SUPERADMIN\",\"iat\":0,\"exp\":99999999999}",
                "{\"iss\":\"gomarket\",\"sub\":\"a@x.com\",\"iat\":0,\"exp\":99999999999}",
                "no-es-json"}) {
            String payload = b64(json);
            String firma = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal((cabecera + "." + payload).getBytes(StandardCharsets.UTF_8)));
            es401(() -> jwt.verificar(cabecera + "." + payload + "." + firma));
        }
    }

    @Test
    void vencidoJustoEnElLimiteSeRechazaYUnSegundoAntesNo() {
        Identidad ana = new Identidad("ana@x.com", Rol.CLIENTE);
        String token = new JwtService(CLAVE, Duration.ofMinutes(15), Clock.fixed(AHORA.minusSeconds(15 * 60), ZoneOffset.UTC)).emitir(ana);
        NoAutenticadoException e = assertThrows(NoAutenticadoException.class, () -> jwt.verificar(token));
        assertTrue(e.getMessage().contains("venció"));
        String vigente = new JwtService(CLAVE, Duration.ofMinutes(15), Clock.fixed(AHORA.minusSeconds(15 * 60 - 1), ZoneOffset.UTC)).emitir(ana);
        assertEquals(ana, jwt.verificar(vigente));
    }

    @Test
    void laClaveDebeTenerAlMenos32BytesYLaVidaSeInforma() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService(new byte[31], Duration.ofMinutes(15), Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class, () -> new JwtService(null, Duration.ofMinutes(15), Clock.systemUTC()));
        assertEquals(900, jwt.segundosDeVida());
    }

    @Test
    void enProduccionLaVidaDelTokenEsDe15Minutos() {
        System.setProperty("gomarket.jwt.secret", "clave-de-sistema-para-el-test-de-32-bytes");
        try {
            JwtService produccion = new JwtService();
            produccion.iniciar();
            assertEquals(15 * 60, produccion.segundosDeVida());
            assertEquals(Rol.ADMIN, produccion.verificar(produccion.emitir(new Identidad("a@x.com", Rol.ADMIN))).rol());
        } finally {
            System.clearProperty("gomarket.jwt.secret");
        }
        JwtService sinClave = new JwtService();
        sinClave.iniciar(); // clave aleatoria: igual funciona (demo), pero no sobrevive a un reinicio
        assertNotNull(sinClave.verificar(sinClave.emitir(new Identidad("b@x.com", Rol.CLIENTE))));
    }
}
