package ar.edu.desarrolloappii.ecommerce.seguridad.repository;

import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Rol;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Usuario;
import ar.edu.desarrolloappii.ecommerce.seguridad.service.PasswordHasher;
import jakarta.annotation.PostConstruct;
import jakarta.ejb.DependsOn;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.inject.Inject;
import java.time.Instant;

/**
 * Crea las dos cuentas de demostración (las mismas del front y del manual) si todavía no existen.
 * Corre al arrancar, después de las migraciones. Las claves son de DEMO, documentadas, y se guardan
 * hasheadas: no son secretos. Es idempotente: no pisa una cuenta existente.
 */
@Singleton
@Startup
@DependsOn("Migraciones")
public class SemillaDeCuentas {
    @Inject UsuarioRepository usuarios;
    @Inject PasswordHasher hasher;

    @PostConstruct
    void sembrar() {
        crear("Ana Gómez", "cliente@gomarket.com.ar", "cliente123", Rol.CLIENTE);
        crear("Rodrigo Nieva", "admin@gomarket.com.ar", "admin123", Rol.ADMIN);
    }

    private void crear(String nombre, String email, String clave, Rol rol) {
        if (usuarios.buscarPorEmail(email).isEmpty()) {
            usuarios.guardarSiNoExiste(new Usuario(nombre, email, rol, hasher.hashear(clave), Instant.now()));
        }
    }
}
