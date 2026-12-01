package ar.edu.desarrolloappii.ecommerce.ia.service;

import static org.junit.jupiter.api.Assertions.*;

import ar.edu.desarrolloappii.ecommerce.ia.domain.CriteriosSugeridos;
import ar.edu.desarrolloappii.ecommerce.ia.domain.SalidaModelo;
import ar.edu.desarrolloappii.ecommerce.catalogo.service.CriteriosDeBusqueda;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Salida insegura del modelo (OWASP LLM05): lo que devuelve el LLM se valida contra el contrato antes
 * de llegar al catálogo. Si una inyección de prompt lograra que el modelo devuelva HTML, otra categoría
 * o un precio absurdo, el gateway lo descarta y usa el fallback.
 */
class ValidacionSalidaModeloTest {

    private static SalidaModelo sugerencia(String q, String categoria, String orden, Double precio) {
        return new SalidaModelo("sugerencia", new CriteriosSugeridos(q, categoria, orden, true, precio));
    }

    @Test
    void unaSugerenciaDentroDelContratoEsValida() {
        assertNull(GatewayIA.validar(sugerencia("auriculares", "audio", "precio-asc", 300000.0)));
        assertNull(GatewayIA.validar(sugerencia("", "todas", "relevancia", null)));
    }

    @ParameterizedTest(name = "texto «{0}» → inválido")
    @ValueSource(strings = {"<script>alert(1)</script>", "auriculares\u0000", "linea\nnueva", "a<b"})
    void textoConMarcadoOControlSeDescarta(String q) {
        assertEquals("texto inválido", GatewayIA.validar(sugerencia(q, "audio", "relevancia", null)));
    }

    @Test
    void textoNuloODemasiadoLargoSeDescarta() {
        assertEquals("texto inválido", GatewayIA.validar(sugerencia(null, "audio", "relevancia", null)));
        assertEquals("texto inválido", GatewayIA.validar(sugerencia("x".repeat(101), "audio", "relevancia", null)));
        assertNull(GatewayIA.validar(sugerencia("x".repeat(100), "audio", "relevancia", null)));
    }

    @ParameterizedTest(name = "categoría «{0}» → inválida")
    @ValueSource(strings = {"armas", "AUDIO", "../admin", ""})
    void categoriaFueraDeLaListaSeDescarta(String categoria) {
        assertEquals("categoría inválida", GatewayIA.validar(sugerencia("x", categoria, "relevancia", null)));
    }

    @Test
    void ordenFueraDeLaListaSeDescarta() {
        assertEquals("orden inválido", GatewayIA.validar(sugerencia("x", "audio", "precio; DROP TABLE", null)));
    }

    @ParameterizedTest(name = "precio {0} → inválido")
    @CsvSource({"0", "-1", "1000000001"})
    void precioFueraDeRangoSeDescarta(double precio) {
        assertEquals("precio inválido", GatewayIA.validar(sugerencia("x", "audio", "relevancia", precio)));
    }

    @Test
    void precioEnElLimiteSeAcepta() {
        assertNull(GatewayIA.validar(sugerencia("x", "audio", "relevancia", 1_000_000_000.0)));
    }

    @ParameterizedTest(name = "estado nulo o desconocido → inválido")
    @NullSource
    @ValueSource(strings = {"ejecutar", "SUGERENCIA"})
    void estadoDesconocidoSeDescarta(String estado) {
        assertNotNull(GatewayIA.validar(new SalidaModelo(estado, CriteriosSugeridos.vacios())));
    }

    @Test
    void salidaNulaSeDescarta() {
        assertEquals("salida vacía", GatewayIA.validar(null));
    }

    @Test
    void sinModeloElGatewayLoInforma() {
        GatewayIA g = new GatewayIA(null, null, 100);
        assertEquals("-", g.nombreModelo());
        assertEquals("-", g.versionPrompt());
        assertEquals("reglas", g.interpretar("auriculares").origen());
    }

    @ParameterizedTest(name = "orden «{0}» → {1}")
    @CsvSource({"precio-asc,PRECIO_ASC", "PRECIO-DESC,PRECIO_DESC", "rating,RATING", "nombre,NOMBRE", "inventado,RELEVANCIA", ",RELEVANCIA"})
    void ordenDeBusquedaSeLeeSinDistinguirMayusculas(String texto, CriteriosDeBusqueda.Orden esperado) {
        assertEquals(esperado, CriteriosDeBusqueda.Orden.desde(texto));
    }

    @Test
    void criteriosDeBusquedaDetectanFiltros() {
        assertFalse(CriteriosDeBusqueda.sinFiltros().filtraPorCategoria());
        assertFalse(CriteriosDeBusqueda.sinFiltros().filtraPorTexto());
        var c = new CriteriosDeBusqueda("  ", "audio", CriteriosDeBusqueda.Orden.RATING, true, null);
        assertTrue(c.filtraPorCategoria());
        assertFalse(c.filtraPorTexto());
        assertFalse(c.sinCategoria().filtraPorCategoria());
        assertFalse(new CriteriosDeBusqueda(null, null, null, false, null).filtraPorCategoria());
        assertFalse(new CriteriosDeBusqueda("x", " ", null, false, null).filtraPorCategoria());
        assertEquals("precio-asc", CriteriosDeBusqueda.Orden.PRECIO_ASC.valor());
    }
}
