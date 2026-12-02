package ar.edu.desarrolloappii.ecommerce.seguridad.repository;

import ar.edu.desarrolloappii.ecommerce.seguridad.domain.ConflictoException;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Rol;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.Usuario;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import java.util.List;
import java.util.Optional;

/**
 * Repository de cuentas con JPA (Data Mapper: el dominio usa el record {@code Usuario}, nunca la entidad).
 * Reemplaza a {@link UsuarioEnMemoria} en el contenedor: las cuentas sobreviven a un reinicio (DEF-15).
 */
@Stateless
public class UsuarioJpa implements UsuarioRepository {
    @PersistenceContext(unitName = "gomarket")
    EntityManager em;

    public UsuarioJpa() { }

    /** Para probar el Repository sin contenedor. */
    public UsuarioJpa(EntityManager em) { this.em = em; }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        return Optional.ofNullable(em.find(UsuarioEntity.class, UsuarioEnMemoria.normalizar(email))).map(UsuarioJpa::dominio);
    }

    /** Dos registros simultáneos con el mismo correo: gana uno; al otro la PK lo rechaza y responde 409. */
    @Override
    public boolean guardarSiNoExiste(Usuario usuario) {
        String email = UsuarioEnMemoria.normalizar(usuario.email());
        if (em.find(UsuarioEntity.class, email) != null) return false;
        UsuarioEntity fila = new UsuarioEntity();
        fila.email = email;
        fila.nombre = usuario.nombre();
        fila.rol = usuario.rol().name();
        fila.claveHash = usuario.claveHash();
        fila.creadoEn = usuario.creadoEn();
        try {
            em.persist(fila);
            em.flush();
            return true;
        } catch (PersistenceException carrera) {
            throw new ConflictoException("Ya existe una cuenta con ese correo.");
        }
    }

    @Override
    public List<Usuario> listar() {
        return em.createQuery("select u from UsuarioEntity u order by u.creadoEn", UsuarioEntity.class)
                .getResultStream().map(UsuarioJpa::dominio).toList();
    }

    static Usuario dominio(UsuarioEntity u) {
        return new Usuario(u.nombre, u.email, Rol.valueOf(u.rol), u.claveHash, u.creadoEn);
    }
}
