package ar.edu.desarrolloappii.ecommerce.catalogo.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class ProductoTest {

    @ParameterizedTest(name = "activo={0}, stock={1} → se puede comprar: {2}")
    @CsvSource({"true,1,true", "true,0,false", "false,5,false", "false,0,false", "true,-1,false"})
    void soloSeCompraSiEstaActivoYHayUnidades(boolean activo, int stock, boolean esperado) {
        Producto p = new Producto();
        p.setActivo(activo);
        p.setStock(stock);
        assertEquals(esperado, p.hayStock());
    }

    @Test
    void destacadoSaleDeLasEtiquetasYLasListasNuncaSonNull() {
        Producto p = new Producto();
        assertFalse(p.estaDestacado());
        p.setEtiquetas(List.of("oferta", "destacado"));
        assertTrue(p.estaDestacado());
        p.setEtiquetas(null);
        p.setDestacados(null);
        assertNotNull(p.getEtiquetas());
        assertNotNull(p.getDestacados());
        assertFalse(p.estaDestacado());
    }

    @Test
    void conservaLosDatosDeLaSemilla() {
        Producto p = new Producto();
        p.setId(7); p.setSku("AUD-7"); p.setNombre("Auriculares"); p.setMarca("Sonido");
        p.setCategoria("audio"); p.setPrecio(new BigDecimal("1000")); p.setPrecioAnterior(new BigDecimal("1200"));
        p.setRating(4.5); p.setResenias(12); p.setArte("auriculares"); p.setDescripcion("Inalámbricos");
        p.setDestacados(List.of("Bluetooth"));
        assertAll(
                () -> assertEquals(7, p.getId()), () -> assertEquals("AUD-7", p.getSku()),
                () -> assertEquals("Auriculares", p.getNombre()), () -> assertEquals("Sonido", p.getMarca()),
                () -> assertEquals("audio", p.getCategoria()), () -> assertEquals(new BigDecimal("1000"), p.getPrecio()),
                () -> assertEquals(new BigDecimal("1200"), p.getPrecioAnterior()), () -> assertEquals(4.5, p.getRating()),
                () -> assertEquals(12, p.getResenias()), () -> assertEquals("auriculares", p.getArte()),
                () -> assertEquals("Inalámbricos", p.getDescripcion()), () -> assertEquals(List.of("Bluetooth"), p.getDestacados()),
                () -> assertFalse(p.isActivo()));
    }

    @Test
    void categoriaConservaSusDatos() {
        Categoria c = new Categoria();
        c.setId(3); c.setSlug("audio"); c.setNombre("Audio"); c.setBajada("Sonido"); c.setIcono("auriculares");
        assertAll(() -> assertEquals(3, c.getId()), () -> assertEquals("audio", c.getSlug()),
                () -> assertEquals("Audio", c.getNombre()), () -> assertEquals("Sonido", c.getBajada()),
                () -> assertEquals("auriculares", c.getIcono()));
    }
}
