package ar.edu.desarrolloappii.ecommerce.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Tope de tamaño del cuerpo en la API (OWASP API4, consumo de recursos): ningún request legítimo de
 * GOMARKET supera unos pocos KB (un pedido de 50 ítems ocupa ~2 KB). Más de 64 KB → 413 en Problem Details,
 * sin leer el cuerpo. Undertow además corta en 1 MB (scripts/seguridad.cli) por si llega sin Content-Length.
 */
@WebFilter(urlPatterns = "/api/*")
public class TamanioMaximoFilter extends HttpFilter {
    static final long MAXIMO_BYTES = 64 * 1024;

    @Override
    protected void doFilter(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws IOException, ServletException {
        if (pedido.getContentLengthLong() > MAXIMO_BYTES) {
            respuesta.setStatus(413);
            respuesta.setContentType("application/problem+json");
            respuesta.setCharacterEncoding("UTF-8");
            respuesta.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Contenido demasiado grande\",\"status\":413,"
                    + "\"detail\":\"El cuerpo supera el máximo de 64 KB.\",\"instance\":\""
                    + pedido.getRequestURI().replace("\"", "") + "\"}");
            return;
        }
        cadena.doFilter(pedido, respuesta);
    }
}
