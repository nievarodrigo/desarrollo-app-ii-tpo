package ar.edu.desarrolloappii.ecommerce.catalogo.repository;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Fila de stock_producto (V6). */
@Entity
@Table(name = "stock_producto")
public class StockEntity {
    @Id
    @Column(name = "id_producto")
    public Long idProducto;

    @Column(nullable = false)
    public int disponible;
}
