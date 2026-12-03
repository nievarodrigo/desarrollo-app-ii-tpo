package ar.edu.desarrolloappii.ecommerce.pedido.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.PedidoConfirmado;
import jakarta.jms.DeliveryMode;
import jakarta.jms.JMSContext;
import jakarta.jms.JMSException;
import jakarta.jms.JMSProducer;
import jakarta.jms.JMSRuntimeException;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import jakarta.jms.Queue;
import jakarta.jms.Topic;
import jakarta.json.bind.JsonbBuilder;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Adaptadores JMS sin broker: los tres suscriptores del tópico, el consumidor de la DLQ y los
 * publicadores. Se dobla sólo la infraestructura (Message, JMSContext); la clase bajo prueba es real.
 */
class AdaptadoresMensajeriaTest {

    private static final PedidoConfirmado EVENTO = new PedidoConfirmado("ev-1", PedidoConfirmado.TIPO, 1,
            "2026-12-01T10:00:00Z", "p-1", "p-1", new BigDecimal("1500.00"), "ARS");

    private static String json(Object o) throws Exception {
        try (var jsonb = JsonbBuilder.create()) { return jsonb.toJson(o); }
    }

    private static Message mensajeCon(String cuerpo) throws JMSException {
        Message m = mock(Message.class);
        when(m.getBody(String.class)).thenReturn(cuerpo);
        return m;
    }

    static Stream<Arguments> suscriptores() {
        return Stream.of(
                Arguments.of("notificaciones", (Function<ConsumosDeEventos, MessageListener>) c -> { var m = new NotificacionMDB(); m.consumos = c; return m; }),
                Arguments.of("auditoria", (Function<ConsumosDeEventos, MessageListener>) c -> { var m = new AuditoriaMDB(); m.consumos = c; return m; }),
                Arguments.of("estadisticas", (Function<ConsumosDeEventos, MessageListener>) c -> { var m = new EstadisticasMDB(); m.consumos = c; return m; }));
    }

    @ParameterizedTest(name = "{0}: procesa una vez y descarta el duplicado")
    @MethodSource("suscriptores")
    void cadaSuscriptorEsIdempotente(String nombre, Function<ConsumosDeEventos, MessageListener> crear) throws Exception {
        ConsumosDeEventos consumos = new ConsumosDeEventos();
        MessageListener mdb = crear.apply(consumos);
        mdb.onMessage(mensajeCon(json(EVENTO)));
        mdb.onMessage(mensajeCon(json(EVENTO))); // reentrega del broker
        @SuppressWarnings("unchecked")
        Map<String, Object> resumen = consumos.resumen();
        switch (nombre) {
            case "notificaciones" -> assertEquals(1L, resumen.get("notificacionesEnviadas"));
            case "auditoria" -> assertEquals(1, ((List<?>) resumen.get("auditoria")).size());
            default -> {
                @SuppressWarnings("unchecked") Map<String, Object> e = (Map<String, Object>) resumen.get("estadisticas");
                assertEquals(1L, e.get("pedidosConfirmados"));
                assertEquals(0, new BigDecimal("1500.00").compareTo((BigDecimal) e.get("facturacion")));
            }
        }
    }

    @ParameterizedTest(name = "{0}: si no puede leer el mensaje lanza para que el broker reintente (→ DLQ)")
    @MethodSource("suscriptores")
    void unMensajeIlegibleProvocaRollback(String nombre, Function<ConsumosDeEventos, MessageListener> crear) throws Exception {
        Message roto = mock(Message.class);
        when(roto.getBody(String.class)).thenThrow(new JMSException("cuerpo ilegible"));
        MessageListener mdb = crear.apply(new ConsumosDeEventos());
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> mdb.onMessage(roto));
        assertInstanceOf(JMSException.class, e.getCause());
    }

    @ParameterizedTest(name = "{0}: un evento sin idEvento es inválido")
    @MethodSource("suscriptores")
    void unEventoIncompletoSeRechaza(String nombre, Function<ConsumosDeEventos, MessageListener> crear) throws Exception {
        MessageListener mdb = crear.apply(new ConsumosDeEventos());
        assertThrows(IllegalArgumentException.class, () -> mdb.onMessage(mensajeCon("{\"idPedido\":\"p-1\"}")));
    }

    @Test
    void laDlqRegistraElMensajeConSuColaDeOrigen() throws Exception {
        var mdb = new MensajesMuertosMDB();
        mdb.buzon = new BuzonMensajesMuertosEnMemoria();
        Message m = mensajeCon("{\"id\":\"p-9\"}");
        when(m.getStringProperty(PublicadorPedidos.PROPIEDAD_ID_MENSAJE)).thenReturn("msg-9");
        when(m.propertyExists("_AMQ_ORIG_QUEUE")).thenReturn(true);
        when(m.getStringProperty("_AMQ_ORIG_QUEUE")).thenReturn("jms.queue.ProcesarPedidoQueue");
        mdb.onMessage(m);
        var muerto = mdb.buzon.listar().get(0);
        assertEquals("msg-9", muerto.idMensaje());
        assertEquals("jms.queue.ProcesarPedidoQueue", muerto.colaOrigen());
        assertEquals("{\"id\":\"p-9\"}", muerto.cuerpo());
    }

    @Test
    void laDlqSinColaDeOrigenYNuncaLanza() throws Exception {
        var mdb = new MensajesMuertosMDB();
        mdb.buzon = new BuzonMensajesMuertosEnMemoria();
        Message sinOrigen = mensajeCon("x");
        mdb.onMessage(sinOrigen);
        assertNull(mdb.buzon.listar().get(0).colaOrigen());

        Message roto = mock(Message.class);
        when(roto.getStringProperty(anyString())).thenThrow(new JMSException("roto"));
        assertDoesNotThrow(() -> mdb.onMessage(roto), "un mensaje muerto no debe volver a circular");
        assertEquals(1, mdb.buzon.listar().size());
    }

    private static JMSProducer productorEncadenable(JMSContext jms) {
        JMSProducer productor = mock(JMSProducer.class);
        when(jms.createProducer()).thenReturn(productor);
        when(productor.setDeliveryMode(anyInt())).thenReturn(productor);
        when(productor.setProperty(anyString(), anyString())).thenReturn(productor);
        return productor;
    }

    @Test
    void elPublicadorDeLaColaMandaPersistenteConIdDeMensaje() {
        var publicador = new PublicadorPedidosJms();
        publicador.jms = mock(JMSContext.class);
        publicador.cola = mock(Queue.class);
        JMSProducer productor = productorEncadenable(publicador.jms);

        publicador.publicar(new Pedido("p-1", "PENDIENTE", List.of(), BigDecimal.TEN, "ana@x.com"), "msg-1");

        verify(productor).setDeliveryMode(DeliveryMode.PERSISTENT);
        verify(productor).setProperty(PublicadorPedidos.PROPIEDAD_ID_MENSAJE, "msg-1");
        verify(productor).send(eq(publicador.cola), contains("\"id\":\"p-1\""));
    }

    @Test
    void sinIdExplicitoElPublicadorGeneraUnoDistintoPorEnvio() {
        var publicador = new PublicadorPedidosJms();
        publicador.jms = mock(JMSContext.class);
        JMSProducer productor = productorEncadenable(publicador.jms);
        Pedido pedido = new Pedido("p-2", "PENDIENTE", List.of(), BigDecimal.ONE);
        publicador.publicar(pedido);
        publicador.publicar(pedido);
        var ids = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(productor, times(2)).setProperty(eq(PublicadorPedidos.PROPIEDAD_ID_MENSAJE), ids.capture());
        assertNotEquals(ids.getAllValues().get(0), ids.getAllValues().get(1));
    }

    @Test
    void siElBrokerFallaElErrorSePropagaParaQueQuedePendiente() {
        var publicador = new PublicadorPedidosJms();
        publicador.jms = mock(JMSContext.class);
        when(publicador.jms.createProducer()).thenThrow(new JMSRuntimeException("broker caído"));
        assertThrows(JMSRuntimeException.class,
                () -> publicador.publicar(new Pedido("p-3", "PENDIENTE", List.of(), BigDecimal.ONE), "m"));
    }

    @Test
    void elPublicadorDelTopicoMandaTipoEIdDeEvento() {
        var publicador = new PublicadorDeEventosJms();
        publicador.jms = mock(JMSContext.class);
        publicador.topico = mock(Topic.class);
        JMSProducer productor = productorEncadenable(publicador.jms);

        publicador.publicar(EVENTO);

        verify(productor).setDeliveryMode(DeliveryMode.PERSISTENT);
        verify(productor).setProperty("tipoEvento", PedidoConfirmado.TIPO);
        verify(productor).setProperty(PublicadorPedidos.PROPIEDAD_ID_MENSAJE, "ev-1");
        verify(productor).send(eq(publicador.topico), contains("\"idPedido\":\"p-1\""));
    }

    @Test
    void elPublicadorDelTopicoPropagaLaFallaDelBroker() {
        var publicador = new PublicadorDeEventosJms();
        publicador.jms = mock(JMSContext.class);
        when(publicador.jms.createProducer()).thenThrow(new JMSRuntimeException("caído"));
        assertThrows(JMSRuntimeException.class, () -> publicador.publicar(EVENTO));
    }

    @Test
    void laPublicacionInmediataEntregaLaFilaYNoRompeElRequestSiFalla() {
        var inmediata = new PublicacionInmediata();
        inmediata.entrega = mock(EntregaOutbox.class);
        inmediata.alConfirmar(new OutboxPedidos.FilaOutboxRegistrada("fila-1"));
        verify(inmediata.entrega).entregar("fila-1");

        when(inmediata.entrega.entregar("fila-2")).thenThrow(new IllegalStateException("broker caído"));
        assertDoesNotThrow(() -> inmediata.alConfirmar(new OutboxPedidos.FilaOutboxRegistrada("fila-2")));
    }
}
