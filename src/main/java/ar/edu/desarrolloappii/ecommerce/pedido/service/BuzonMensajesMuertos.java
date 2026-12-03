package ar.edu.desarrolloappii.ecommerce.pedido.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Mensajes que agotaron sus reintentos y llegaron a la DLQ, para que un ADMIN los revise y los reprocese.
 *
 * Puerto: en el contenedor lo implementa {@code BuzonMensajesMuertosJpa} (tabla {@code mensaje_muerto}, V7),
 * así el registro sobrevive a un reinicio del servidor (DEF-21). {@link BuzonMensajesMuertosEnMemoria}
 * queda para los tests sin base.
 */
public interface BuzonMensajesMuertos {
    /** Cuántos mensajes muestra el listado (los más recientes primero). */
    int CAPACIDAD = 200;
    /** El cuerpo se guarda recortado: es para diagnóstico; el reproceso usa el pedido actual de la base. */
    int LARGO_MAXIMO_CUERPO = 2000;

    /** Resumen del mensaje muerto; {@code idPedido} se extrae al registrarlo y es lo que usa el reproceso. */
    record MensajeMuerto(String idMensaje, String colaOrigen, Instant recibido, String cuerpo, String idPedido) { }

    void registrar(String idMensaje, String colaOrigen, String cuerpo);

    List<MensajeMuerto> listar();

    Optional<MensajeMuerto> buscar(String idMensaje);

    /** Lo saca del buzón una vez reprocesado: no se reprocesa dos veces el mismo mensaje muerto. */
    boolean quitar(String idMensaje);

    static String recortar(String cuerpo) {
        if (cuerpo == null) return "";
        return cuerpo.length() > LARGO_MAXIMO_CUERPO ? cuerpo.substring(0, LARGO_MAXIMO_CUERPO) + "…" : cuerpo;
    }

    /** Id del pedido que trae el mensaje ({@code "id":"<uuid>"}), o null si no trae uno reconocible. */
    static String idPedidoDe(String cuerpo) {
        if (cuerpo == null) return null;
        var m = java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F-]{1,36})\"").matcher(cuerpo);
        return m.find() ? m.group(1) : null;
    }
}
