package ar.edu.desarrolloappii.ecommerce.pedido.service;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.catalogo.repository.InventarioRepository;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.EventoPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.SolicitudPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.repository.PedidoEnMemoria;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Identidad;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Rol;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** DEF-16: comprar descuenta stock, sin stock se rechaza, cancelar lo devuelve una sola vez. */
class ReservaDeStockTest {
    private final Map<Long, Integer> stock = new HashMap<>();
    private final PedidoEnMemoria repo = new PedidoEnMemoria();
    private PedidoService servicio;
    private final Identidad ana = new Identidad("ana@x.com", Rol.CLIENTE);

    @BeforeEach
    void preparar() {
        servicio = new PedidoService(new CatalogoDePrueba(), repo, new PublicadorPedidos() {
            @Override public void publicar(Pedido p) { }
            @Override public void publicar(Pedido p, String id) { }
        });
        servicio.inventario = new InventarioRepository() {
            @Override public Map<Long, Integer> disponibles() { return Map.copyOf(stock); }
            @Override public boolean reservar(long id, int c) {
                int d = stock.getOrDefault(id, 0);
                if (c <= 0 || d < c) return false;
                stock.put(id, d - c); return true;
            }
            @Override public void liberar(long id, int c) { stock.merge(id, c, Integer::sum); }
        };
    }

    private static SolicitudPedido pedir(long id, int cantidad) {
        SolicitudPedido s = new SolicitudPedido();
        s.setItems(List.of(new SolicitudPedido.Item(id, cantidad)));
        return s;
    }

    @Test
    void comprarDescuentaElStock() {
        stock.put(1L, 3);
        servicio.crear(pedir(1, 2), ana);
        assertEquals(1, stock.get(1L));
    }

    @Test
    void siOtraCompraSeLlevoLasUltimasUnidadesSeRechazaSinCrearElPedido() {
        stock.put(1L, 1);
        servicio.crear(pedir(1, 1), ana);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> servicio.crear(pedir(1, 1), ana));
        assertTrue(e.getMessage().contains("No hay stock suficiente"));
        assertEquals(1, servicio.listarDe(ana).size(), "el segundo pedido no se guardó");
        assertEquals(0, stock.get(1L));
    }

    @Test
    void cancelarDevuelveElStockUnaSolaVez() {
        stock.put(1L, 3);
        Pedido p = servicio.crear(pedir(1, 2), ana);
        servicio.aplicarEvento(p.getId(), EventoPedido.CANCELAR, ana);
        assertEquals(3, stock.get(1L));
        assertThrows(ar.edu.desarrolloappii.ecommerce.pedido.domain.TransicionInvalidaException.class,
                () -> servicio.aplicarEvento(p.getId(), EventoPedido.CANCELAR, ana), "cancelar dos veces es 409");
        assertEquals(3, stock.get(1L), "no se devuelve dos veces");
    }

    @Test
    void confirmarNoDevuelveStock() {
        stock.put(1L, 3);
        Pedido p = servicio.crear(pedir(1, 1), ana);
        repo.aplicar(p.getId(), EventoPedido.MENSAJE_PROCESADO);
        servicio.aplicarEvento(p.getId(), EventoPedido.CONFIRMAR, new Identidad("admin@x.com", Rol.ADMIN));
        assertEquals(2, stock.get(1L));
    }
}
