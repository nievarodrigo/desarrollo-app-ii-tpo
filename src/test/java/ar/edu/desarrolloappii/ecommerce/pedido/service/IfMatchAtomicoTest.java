package ar.edu.desarrolloappii.ecommerce.pedido.service;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.pedido.domain.EventoPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.SolicitudPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.repository.PedidoEnMemoria;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Identidad;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Rol;
import ar.edu.desarrolloappii.ecommerce.shared.exception.PrecondicionFallidaException;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * If-Match sin ventana: la versión se compara contra el pedido que lee la misma operación que escribe
 * (en el contenedor, con bloqueo de escritura y en la misma transacción), no contra una lectura anterior.
 */
class IfMatchAtomicoTest {
    private static final String ID = "99999999-8888-7777-6666-555555555555";
    private static final Identidad ADMIN = new Identidad("admin@x.com", Rol.ADMIN);
    private final PedidoEnMemoria repo = new PedidoEnMemoria();
    private PedidoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new PedidoService(new CatalogoDePrueba(), repo, new PublicadorPedidos() {
            @Override public void publicar(Pedido p) { }
            @Override public void publicar(Pedido p, String id) { }
        });
        repo.guardar(new Pedido(ID, "PROCESADO", List.of(new SolicitudPedido.Item(1, 1)), BigDecimal.TEN, "ana@x.com"));
    }

    @Test
    void siOtroLoCambioEntreLaLecturaDelClienteYLaEscrituraResponde412YNoPisaNada() {
        String versionQueVioElCliente = "PROCESADO";
        servicio.aplicarEvento(ID, EventoPedido.CANCELAR, ADMIN); // otro operador lo cancela en el medio

        assertThrows(PrecondicionFallidaException.class, () -> servicio.aplicarEvento(ID, EventoPedido.CONFIRMAR, ADMIN,
                actual -> versionQueVioElCliente.equals(actual.getEstado())));
        assertEquals("CANCELADO", repo.obtener(ID).getEstado(), "el cambio del otro operador queda intacto");
    }

    @Test
    void laPrecondicionSeEvaluaSobreElPedidoQueSeVaAEscribir() {
        AtomicReference<String> visto = new AtomicReference<>();
        Pedido confirmado = servicio.aplicarEvento(ID, EventoPedido.CONFIRMAR, ADMIN, actual -> {
            visto.set(actual.getEstado());
            return true;
        });
        assertEquals("PROCESADO", visto.get());
        assertEquals("CONFIRMADO", confirmado.getEstado());
    }
}
