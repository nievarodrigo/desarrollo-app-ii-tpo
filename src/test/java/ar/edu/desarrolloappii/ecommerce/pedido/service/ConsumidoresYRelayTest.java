package ar.edu.desarrolloappii.ecommerce.pedido.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.SolicitudPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.repository.PedidoEnMemoria;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.json.bind.JsonbBuilder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Consumidor de la cola (caminos de error y rehidratación) y relay del outbox. */
class ConsumidoresYRelayTest {

    private static String json(Pedido p) throws Exception {
        try (var jsonb = JsonbBuilder.create()) { return jsonb.toJson(p); }
    }

    private static Pedido completo(String id, String estado) {
        return new Pedido(id, estado, List.of(new SolicitudPedido.Item(1, 2)), new BigDecimal("100"), "ana@x.com");
    }

    @Test
    void onMessageLeeCuerpoEIdDelMensaje() throws Exception {
        var repo = new PedidoEnMemoria();
        repo.guardar(completo("p-1", "PENDIENTE"));
        var mdb = new ProcesarPedidoMDB(repo);
        Message m = mock(Message.class);
        when(m.getBody(String.class)).thenReturn(json(completo("p-1", "PENDIENTE")));
        when(m.getStringProperty(PublicadorPedidos.PROPIEDAD_ID_MENSAJE)).thenReturn("msg-1");
        mdb.onMessage(m);
        mdb.onMessage(m); // reentrega con el mismo id: no hay segundo efecto
        assertEquals("PROCESADO", repo.obtener("p-1").getEstado());
    }

    @Test
    void unMensajeIlegibleHaceRollbackParaReentregar() throws Exception {
        Message m = mock(Message.class);
        when(m.getBody(String.class)).thenThrow(new JMSException("roto"));
        assertThrows(IllegalStateException.class, () -> new ProcesarPedidoMDB(new PedidoEnMemoria()).onMessage(m));
    }

    @Test
    void unPedidoDesconocidoSeReconstruyeSiElMensajeEstaCompleto() throws Exception {
        var repo = new PedidoEnMemoria();
        new ProcesarPedidoMDB(repo).procesar(json(completo("p-2", "ERROR_ENVIO")), "m-2");
        assertEquals("PROCESADO", repo.obtener("p-2").getEstado());
        assertEquals("ana@x.com", repo.obtener("p-2").getCliente());
    }

    @Test
    void unPedidoDesconocidoConMensajeIncompletoVaALaDlq() throws Exception {
        var repo = new PedidoEnMemoria();
        var mdb = new ProcesarPedidoMDB(repo);
        Pedido sinCliente = new Pedido("p-3", "PENDIENTE", List.of(new SolicitudPedido.Item(1, 1)), BigDecimal.ONE);
        assertThrows(IllegalStateException.class, () -> mdb.procesar(json(sinCliente), "m-3"));
        Pedido sinItems = new Pedido("p-4", "PENDIENTE", List.of(), BigDecimal.ONE, "ana@x.com");
        assertThrows(IllegalStateException.class, () -> mdb.procesar(json(sinItems), "m-4"));
        assertThrows(IllegalStateException.class, () -> mdb.procesar(json(completo("p-5", "PROCESADO")), "m-5"));
        assertThrows(IllegalStateException.class, () -> mdb.procesar("{}", "m-6"));
        assertNull(repo.obtener("p-3"));
    }

    @Test
    void unPedidoCanceladoAntesDeProcesarseSeDescartaSinReintentar() throws Exception {
        var repo = new PedidoEnMemoria();
        repo.guardar(completo("p-7", "CANCELADO"));
        var registro = new RegistroDeMensajes();
        new ProcesarPedidoMDB(repo, registro).procesar(json(completo("p-7", "PENDIENTE")), "m-7");
        assertEquals("CANCELADO", repo.obtener("p-7").getEstado());
        assertTrue(registro.yaProcesado("m-7"), "no se reentrega para siempre");
    }

    @SuppressWarnings("unchecked")
    @Test
    void elRelayEntregaCadaFilaPendienteYCuentaLasPublicadas() {
        var relay = new RelayOutbox();
        relay.em = mock(EntityManager.class);
        relay.entrega = mock(EntregaOutbox.class);
        TypedQuery<String> ids = mock(TypedQuery.class);
        when(relay.em.createQuery(contains("select e.id"), eq(String.class))).thenReturn(ids);
        when(ids.setMaxResults(100)).thenReturn(ids);
        when(ids.getResultList()).thenReturn(List.of("a", "b", "c"));
        when(relay.entrega.entregar("a")).thenReturn(true);
        when(relay.entrega.entregar("b")).thenReturn(false); // broker caído: queda pendiente
        when(relay.entrega.entregar("c")).thenReturn(true);

        assertEquals(2, relay.publicarPendientes());
        relay.programado();
        verify(relay.entrega, times(2)).entregar("b");
    }

    @SuppressWarnings("unchecked")
    @Test
    void elRelayCuentaLosEventosPendientesDelTopico() {
        var relay = new RelayOutbox();
        relay.em = mock(EntityManager.class);
        TypedQuery<Long> cuenta = mock(TypedQuery.class);
        when(relay.em.createQuery(contains("count(e)"), eq(Long.class))).thenReturn(cuenta);
        when(cuenta.getSingleResult()).thenReturn(4L);
        assertEquals(4L, relay.contarPendientes());
    }
}
