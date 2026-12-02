package ar.edu.desarrolloappii.ecommerce.seguridad.repository;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Fila de la tabla usuario (V5). El dominio no la ve: {@link UsuarioJpa} la traduce a {@code Usuario}. */
@Entity
@Table(name = "usuario")
public class UsuarioEntity {
    @Id
    @Column(length = 120)
    public String email;

    @Column(nullable = false, length = 80)
    public String nombre;

    @Column(nullable = false, length = 20)
    public String rol;

    @Column(name = "clave_hash", nullable = false, length = 200)
    public String claveHash;

    @Column(name = "creado_en", nullable = false)
    public Instant creadoEn;
}
