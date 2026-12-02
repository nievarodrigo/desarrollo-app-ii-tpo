package ar.edu.desarrolloappii.ecommerce.pedido.service;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.domain.SolicitudPedido;
import ar.edu.desarrolloappii.ecommerce.pedido.repository.PedidoEnMemoria;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Identidad;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Rol;
import ar.edu.desarrolloappii.ecommerce.shared.exception.RecursoNoEncontradoException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Valores límite de las reglas del pedido. Existen porque una mutación manual (cambiar el tope de 50 ítems
 * a 500) no hacía fallar ningún test: si alguien cambia un límite, estos tests tienen que fallar.
 * Catálogo de prueba: cada producto vale 50.000 y tiene stock 3.
 */
class LimitesDelPedidoTest {
    private final CatalogoDePrueba catalogo = new CatalogoDePrueba();

    private static SolicitudPedido conItems(List<SolicitudPedido.Item> items) {
        SolicitudPedido s = new SolicitudPedido();
        s.setItems(items);
        return s;
    }

    private static List<SolicitudPedido.Item> distintos(int cantidadDeProductos) {
        return IntStream.rangeClosed(1, cantidadDeProductos).mapToObj(i -> new SolicitudPedido.Item(i, 1)).toList();
    }

    @Test
    void cincuentaProductosDistintosSeAceptanYCincuentaYUnoNo() {
        assertEquals(new BigDecimal("2500000"), PedidoService.validarYCalcular(conItems(distintos(50)), catalogo));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> PedidoService.validarYCalcular(conItems(distintos(51)), catalogo));
        assertTrue(e.getMessage().contains("entre 1 y 50"), e.getMessage());
    }

    @ParameterizedTest(name = "{0} unidad(es) → total {1}")
    @CsvSource({
            "1, 58900",    // 50.000 + envío 8.900
            "2, 108900",   // 100.000 + envío
            "3, 150000"    // justo el umbral: envío gratis (150.000 inclusive)
    })
    void elEnvioEsGratisDesdeCientoCincuentaMilInclusive(int unidades, String total) {
        assertEquals(new BigDecimal(total),
                PedidoService.validarYCalcular(conItems(List.of(new SolicitudPedido.Item(1, unidades))), catalogo));
    }

    @Test
    void elStockJustoSeAceptaYUnaUnidadMasNo() {
        assertDoesNotThrow(() -> PedidoService.validarYCalcular(conItems(List.of(new SolicitudPedido.Item(7, 3))), catalogo));
        assertThrows(IllegalArgumentException.class,
                () -> PedidoService.validarYCalcular(conItems(List.of(new SolicitudPedido.Item(7, 4))), catalogo));
    }

    @ParameterizedTest(name = "producto {0}, cantidad {1} → 400")
    @CsvSource({"1, 0", "1, -1", "0, 1", "-5, 1"})
    void cantidadesEIdsNoPositivosSeRechazan(long producto, int cantidad) {
        assertThrows(IllegalArgumentException.class,
                () -> PedidoService.validarYCalcular(conItems(List.of(new SolicitudPedido.Item(producto, cantidad))), catalogo));
    }

    @Test
    void unItemNuloOUnaListaNulaSeRechazan() {
        List<SolicitudPedido.Item> conNulo = new ArrayList<>();
        conNulo.add(null);
        assertThrows(IllegalArgumentException.class, () -> PedidoService.validarYCalcular(conItems(conNulo), catalogo));
        assertThrows(IllegalArgumentException.class, () -> PedidoService.validarYCalcular(conItems(null), catalogo));
        assertThrows(IllegalArgumentException.class, () -> PedidoService.validarYCalcular(null, catalogo));
    }

    @Test
    void misPedidosDevuelveSoloLosPropiosYComoMaximoCincuenta() {
        PedidoEnMemoria repo = new PedidoEnMemoria();
        for (int i = 0; i < 55; i++) repo.guardar(new Pedido("ana-" + i, "PENDIENTE", List.of(), BigDecimal.ONE, "ana@x.com"));
        for (int i = 0; i < 3; i++) repo.guardar(new Pedido("beto-" + i, "PENDIENTE", List.of(), BigDecimal.ONE, "beto@x.com"));
        PedidoService servicio = new PedidoService(catalogo, repo, new PublicadorPedidos() {
            @Override public void publicar(Pedido p) { }
            @Override public void publicar(Pedido p, String id) { }
        });
        List<Pedido> deAna = servicio.listarDe(new Identidad("ana@x.com", Rol.CLIENTE));
        assertEquals(50, deAna.size(), "tope de 50 (OWASP API4)");
        assertTrue(deAna.stream().allMatch(p -> p.getCliente().equals("ana@x.com")));
        assertEquals(3, servicio.listarDe(new Identidad("BETO@x.com", Rol.CLIENTE)).size(), "el correo no distingue mayúsculas");
        assertEquals(0, servicio.listarDe(new Identidad("admin@x.com", Rol.ADMIN)).size(), "un ADMIN ve SUS pedidos, no los de todos");
    }

    @Test
    void elDuenioVeSuPedidoSinImportarMayusculasYUnAjenoEs404() {
        PedidoEnMemoria repo = new PedidoEnMemoria();
        repo.guardar(new Pedido("p-1", "PENDIENTE", List.of(), BigDecimal.ONE, "ana@x.com"));
        PedidoService servicio = new PedidoService(catalogo, repo, new PublicadorPedidos() {
            @Override public void publicar(Pedido p) { }
            @Override public void publicar(Pedido p, String id) { }
        });
        assertEquals("p-1", servicio.obtener("p-1", new Identidad("ANA@x.com", Rol.CLIENTE)).getId());
        assertEquals("p-1", servicio.obtener("p-1", new Identidad("admin@x.com", Rol.ADMIN)).getId());
        assertThrows(RecursoNoEncontradoException.class, () -> servicio.obtener("p-1", new Identidad("beto@x.com", Rol.CLIENTE)));
        assertThrows(RecursoNoEncontradoException.class,
                () -> servicio.aplicarEvento("p-1", ar.edu.desarrolloappii.ecommerce.pedido.domain.EventoPedido.CANCELAR,
                        new Identidad("beto@x.com", Rol.CLIENTE)));
        assertEquals("PENDIENTE", repo.obtener("p-1").getEstado(), "el ajeno no pudo cancelarlo");
    }
}
