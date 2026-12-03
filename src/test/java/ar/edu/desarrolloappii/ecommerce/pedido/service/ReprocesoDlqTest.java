package ar.edu.desarrolloappii.ecommerce.pedido.service;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.SolicitudPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.repository.PedidoEnMemoria;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.ConflictoException;
import ar.edu.desarrolloappii.ecommerce.shared.exception.ContenidoNoProcesableException;
import ar.edu.desarrolloappii.ecommerce.shared.exception.RecursoNoEncontradoException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReprocesoDlqTest {
    private static final String ID = "11111111-2222-3333-4444-555555555555";
    private final BuzonMensajesMuertos buzon = new BuzonMensajesMuertosEnMemoria();
    private final PedidoEnMemoria repo = new PedidoEnMemoria();
    private final List<Pedido> publicados = new ArrayList<>();
    private ReprocesoDlq reproceso;

    @BeforeEach
    void preparar() {
        reproceso = new ReprocesoDlq(buzon, repo, new PublicadorPedidos() {
            @Override public void publicar(Pedido p) { publicados.add(p); }
            @Override public void publicar(Pedido p, String id) { publicados.add(p); }
        });
    }

    private void pedido(String estado) {
        repo.guardar(new Pedido(ID, estado, List.of(new SolicitudPedido.Item(1, 1)), BigDecimal.TEN, "ana@x.com"));
        buzon.registrar("m-1", "jms.queue.ProcesarPedidoQueue", "{\"cliente\":\"ana@x.com\",\"id\":\"" + ID + "\"}");
    }

    @Test
    void republicaElPedidoQueSigueEsperandoYLoSacaDeLaDlq() {
        pedido("ERROR_ENVIO");
        assertEquals(ID, reproceso.reprocesar("m-1").getId());
        assertEquals(1, publicados.size());
        assertTrue(buzon.listar().isEmpty(), "no se reprocesa dos veces");
        assertThrows(RecursoNoEncontradoException.class, () -> reproceso.reprocesar("m-1"));
    }

    @Test
    void unPedidoQueYaAvanzoEsConflicto409() {
        pedido("PROCESADO");
        ConflictoException e = assertThrows(ConflictoException.class, () -> reproceso.reprocesar("m-1"));
        assertEquals(409, e.status());
        assertTrue(publicados.isEmpty());
        assertEquals(1, buzon.listar().size(), "queda como registro");
    }

    @Test
    void unMensajeSinPedidoReconocibleEs422() {
        buzon.registrar("m-2", null, "basura");
        assertEquals(422, assertThrows(ContenidoNoProcesableException.class, () -> reproceso.reprocesar("m-2")).status());
        buzon.registrar("m-3", null, "{\"id\":\"" + ID + "\"}");
        assertEquals(422, assertThrows(ContenidoNoProcesableException.class, () -> reproceso.reprocesar("m-3")).status());
        buzon.registrar("m-4", null, null);
        assertThrows(ContenidoNoProcesableException.class, () -> reproceso.reprocesar("m-4"));
        assertTrue(publicados.isEmpty());
    }

    @Test
    void unIdQueNoEstaEnLaDlqEs404() {
        assertThrows(RecursoNoEncontradoException.class, () -> reproceso.reprocesar("no-existe"));
        assertThrows(RecursoNoEncontradoException.class, () -> reproceso.reprocesar(null));
        assertFalse(buzon.quitar(null));
    }
}
