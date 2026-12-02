package ar.edu.desarrolloappii.ecommerce.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cabeceras de seguridad en TODAS las respuestas (tienda estática y API), criterio SEC de la Clase 11
 * y eje D de los criterios de testing: CSP, HSTS, X-Content-Type-Options, anti-framing, Referrer-Policy.
 *
 * <ul>
 *   <li>CSP sin {@code 'unsafe-inline'} ni {@code 'unsafe-eval'}: el único script en línea de index.html
 *       (aplica el tema antes de pintar) va autorizado por su hash SHA-256. Si se edita ese script,
 *       hay que recalcular el hash (lo verifica {@code CabecerasDeSeguridadFilterTest}).</li>
 *   <li>Sin CORS: el front se sirve desde el mismo origen que la API, así que no se emite
 *       {@code Access-Control-Allow-Origin} (nunca comodín con credenciales).</li>
 *   <li>La API no se cachea en intermediarios ({@code Cache-Control: no-store}) salvo que el recurso
 *       defina su propia política (p. ej. GET de pedido con ETag).</li>
 * </ul>
 */
@WebFilter(urlPatterns = "/*")
public class CabecerasDeSeguridadFilter extends HttpFilter {
    /** Hash del script en línea de index.html (tema guardado). */
    static final String HASH_SCRIPT_TEMA = "'sha256-KQwtZJsetV/1CNlv68slmofyp2M1aNCn7Rv57c1RXvE='";

    static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self' " + HASH_SCRIPT_TEMA,
            "style-src 'self'",
            "font-src 'self'",
            "img-src 'self' data:",
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    static final Map<String, String> CABECERAS = new LinkedHashMap<>();
    static {
        CABECERAS.put("Content-Security-Policy", CSP);
        CABECERAS.put("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        CABECERAS.put("X-Content-Type-Options", "nosniff");
        CABECERAS.put("X-Frame-Options", "DENY");
        CABECERAS.put("Referrer-Policy", "no-referrer");
        CABECERAS.put("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=()");
        CABECERAS.put("Cross-Origin-Opener-Policy", "same-origin");
        CABECERAS.put("Cross-Origin-Resource-Policy", "same-origin");
        CABECERAS.put("Cross-Origin-Embedder-Policy", "require-corp"); // aislamiento de sitio (Spectre)
    }

    @Override
    protected void doFilter(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws IOException, ServletException {
        CABECERAS.forEach(respuesta::setHeader);
        String ruta = pedido.getRequestURI().substring(pedido.getContextPath().length());
        // El GET de un pedido define su propia política (private, no-cache + ETag): no se pisa.
        boolean politicaPropia = "GET".equals(pedido.getMethod()) && ruta.startsWith("/api/v1/pedidos/");
        if (ruta.startsWith("/api/") && !politicaPropia) {
            respuesta.setHeader("Cache-Control", "no-store");
        }
        cadena.doFilter(pedido, respuesta);
    }
}
