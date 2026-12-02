package ar.edu.desarrolloappii.ecommerce.config;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class CabecerasDeSeguridadFilterTest {

    @Test
    void laCspNoPermiteCodigoEnLineaNiEval() {
        String csp = CabecerasDeSeguridadFilter.CSP;
        assertFalse(csp.contains("unsafe-inline"), csp);
        assertFalse(csp.contains("unsafe-eval"), csp);
        assertTrue(csp.contains("frame-ancestors 'none'"));
        assertTrue(csp.contains("object-src 'none'"));
        assertTrue(csp.startsWith("default-src 'self'"));
        assertFalse(csp.contains("https://"), "sin terceros: las fuentes se sirven desde el propio servidor");
    }

    @Test
    void incluyeLasCabecerasQuePideElEjeD() {
        var c = CabecerasDeSeguridadFilter.CABECERAS;
        assertEquals("nosniff", c.get("X-Content-Type-Options"));
        assertTrue(c.get("Strict-Transport-Security").startsWith("max-age=31536000"));
        assertEquals("DENY", c.get("X-Frame-Options"));
        assertNotNull(c.get("Referrer-Policy"));
        assertFalse(c.containsKey("Access-Control-Allow-Origin"), "sin CORS: mismo origen");
    }

    /** Si alguien edita el script en línea de index.html sin actualizar el hash, la tienda queda sin tema: falla acá. */
    @Test
    void elHashDeLaCspCoincideConElScriptEnLineaDeIndex() throws Exception {
        String html = Files.readString(Path.of("src/main/webapp/index.html"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("<script>(.*?)</script>", Pattern.DOTALL).matcher(html);
        assertTrue(m.find(), "index.html debería tener el script del tema");
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(m.group(1).getBytes(StandardCharsets.UTF_8));
        String esperado = "'sha256-" + Base64.getEncoder().encodeToString(hash) + "'";
        assertEquals(esperado, CabecerasDeSeguridadFilter.HASH_SCRIPT_TEMA);
        assertFalse(m.find(), "un segundo script en línea necesita su propio hash en la CSP");
        assertFalse(html.contains(" style=\""), "estilos en línea: la CSP los bloquea");
    }
}
