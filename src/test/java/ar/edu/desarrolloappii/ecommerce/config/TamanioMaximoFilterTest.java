package ar.edu.desarrolloappii.ecommerce.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;

class TamanioMaximoFilterTest {

    @Test
    void unCuerpoDeMasDe64KbRecibe413EnProblemDetailsSinLlegarALaApi() throws Exception {
        HttpServletRequest pedido = mock(HttpServletRequest.class);
        HttpServletResponse respuesta = mock(HttpServletResponse.class);
        FilterChain cadena = mock(FilterChain.class);
        StringWriter cuerpo = new StringWriter();
        when(pedido.getContentLengthLong()).thenReturn(TamanioMaximoFilter.MAXIMO_BYTES + 1);
        when(pedido.getRequestURI()).thenReturn("/ecommerce/api/v1/ia/interpretar");
        when(respuesta.getWriter()).thenReturn(new PrintWriter(cuerpo));

        new TamanioMaximoFilter().doFilter(pedido, respuesta, cadena);

        verify(respuesta).setStatus(413);
        verify(respuesta).setContentType("application/problem+json");
        verify(cadena, never()).doFilter(any(), any());
        assertTrue(cuerpo.toString().contains("\"status\":413"));
    }

    @Test
    void hastaElLimiteYSinContentLengthPasa() throws Exception {
        FilterChain cadena = mock(FilterChain.class);
        for (long largo : new long[] {TamanioMaximoFilter.MAXIMO_BYTES, 10, -1}) {
            HttpServletRequest pedido = mock(HttpServletRequest.class);
            HttpServletResponse respuesta = mock(HttpServletResponse.class);
            when(pedido.getContentLengthLong()).thenReturn(largo);
            new TamanioMaximoFilter().doFilter(pedido, respuesta, cadena);
            verify(respuesta, never()).setStatus(413);
        }
        verify(cadena, times(3)).doFilter(any(), any());
    }
}
