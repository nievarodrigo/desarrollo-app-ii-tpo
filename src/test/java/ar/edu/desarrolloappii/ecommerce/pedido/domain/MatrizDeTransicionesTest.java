package ar.edu.desarrolloappii.ecommerce.pedido.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Patrón State de la entidad central (criterios de testing, eje B): se recorre la matriz COMPLETA
 * estado × evento. Cada transición válida llega al estado esperado; TODA transición inválida lanza
 * TransicionInvalidaException con status 409 y el pedido original no cambia.
 */
class MatrizDeTransicionesTest {

    /** Transiciones válidas (el resto de la matriz es inválida). */
    private static final Map<String, Map<EventoPedido, String>> VALIDAS = Map.of(
            "PENDIENTE_VALIDACION", Map.of(EventoPedido.RESERVA_ACEPTADA, "PENDIENTE",
                    EventoPedido.RESERVA_RECHAZADA, "RECHAZADO", EventoPedido.CANCELAR, "CANCELADO"),
            "PENDIENTE", Map.of(EventoPedido.MENSAJE_PROCESADO, "PROCESADO",
                    EventoPedido.ENVIO_FALLIDO, "ERROR_ENVIO", EventoPedido.CANCELAR, "CANCELADO"),
            "ERROR_ENVIO", Map.of(EventoPedido.REINTENTAR_ENVIO, "PENDIENTE",
                    EventoPedido.CANCELAR, "CANCELADO", EventoPedido.MENSAJE_PROCESADO, "PROCESADO"),
            "PROCESADO", Map.of(EventoPedido.MENSAJE_PROCESADO, "PROCESADO",
                    EventoPedido.CONFIRMAR, "CONFIRMADO", EventoPedido.CANCELAR, "CANCELADO"),
            "CONFIRMADO", Map.of(EventoPedido.CONFIRMAR, "CONFIRMADO", EventoPedido.MENSAJE_PROCESADO, "CONFIRMADO"),
            "RECHAZADO", Map.of(),
            "CANCELADO", Map.of());

    private static Pedido pedido(String estado) {
        return new Pedido("p-1", estado, List.of(), BigDecimal.TEN, "ana@x.com");
    }

    static Stream<Arguments> validas() {
        return VALIDAS.entrySet().stream().flatMap(e -> e.getValue().entrySet().stream()
                .map(t -> Arguments.of(e.getKey(), t.getKey(), t.getValue())));
    }

    static Stream<Arguments> invalidas() {
        return VALIDAS.entrySet().stream().flatMap(e -> Stream.of(EventoPedido.values())
                .filter(ev -> !e.getValue().containsKey(ev))
                .map(ev -> Arguments.of(e.getKey(), ev)));
    }

    @ParameterizedTest(name = "{0} --{1}--> {2}")
    @MethodSource("validas")
    void transicionValida(String desde, EventoPedido evento, String hasta) {
        assertEquals(hasta, pedido(desde).transicionar(evento).getEstado());
    }

    @ParameterizedTest(name = "{0} --{1}--> 409")
    @MethodSource("invalidas")
    void transicionInvalidaEs409YNoCambiaElPedido(String desde, EventoPedido evento) {
        Pedido original = pedido(desde);
        TransicionInvalidaException e = assertThrows(TransicionInvalidaException.class, () -> original.transicionar(evento));
        assertEquals(409, e.status());
        assertTrue(e.getMessage().contains(desde) && e.getMessage().contains(evento.name()), e.getMessage());
        assertEquals(desde, original.getEstado(), "el pedido original no cambia");
    }

    @org.junit.jupiter.api.Test
    void laMatrizCubreTodosLosEstadosYEventos() {
        assertEquals(7, VALIDAS.size());
        long total = validas().count() + invalidas().count();
        assertEquals(7L * EventoPedido.values().length, total, "estado × evento completo");
    }
}
