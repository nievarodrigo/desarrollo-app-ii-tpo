package ar.edu.desarrolloappii.ecommerce.pedido.repository.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Fila de mensaje_muerto (V7): un mensaje que agotó sus reintentos y espera revisión o reproceso. */
@Entity
@Table(name = "mensaje_muerto")
public class MensajeMuertoEntity {
    @Id
    @Column(name = "id_mensaje", length = 200)
    public String idMensaje;

    @Column(name = "cola_origen", length = 200)
    public String colaOrigen;

    @Column(nullable = false)
    public Instant recibido;

    @Column(length = 2001)
    public String cuerpo;

    @Column(name = "id_pedido", length = 36)
    public String idPedido;
}
