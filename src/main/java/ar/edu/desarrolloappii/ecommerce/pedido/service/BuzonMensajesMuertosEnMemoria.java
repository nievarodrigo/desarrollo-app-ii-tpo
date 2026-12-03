package ar.edu.desarrolloappii.ecommerce.pedido.service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/** Buzón de la DLQ en memoria, para los tests sin base. En el contenedor se usa BuzonMensajesMuertosJpa. */
@jakarta.enterprise.inject.Vetoed
public class BuzonMensajesMuertosEnMemoria implements BuzonMensajesMuertos {
    private final Deque<MensajeMuerto> mensajes = new ArrayDeque<>();

    @Override
    public synchronized void registrar(String idMensaje, String colaOrigen, String cuerpo) {
        mensajes.addFirst(new MensajeMuerto(idMensaje, colaOrigen, Instant.now(),
                BuzonMensajesMuertos.recortar(cuerpo), BuzonMensajesMuertos.idPedidoDe(cuerpo)));
        while (mensajes.size() > CAPACIDAD) mensajes.removeLast();
    }

    @Override
    public synchronized List<MensajeMuerto> listar() { return List.copyOf(mensajes); }

    @Override
    public synchronized Optional<MensajeMuerto> buscar(String idMensaje) {
        return mensajes.stream().filter(m -> idMensaje != null && idMensaje.equals(m.idMensaje())).findFirst();
    }

    @Override
    public synchronized boolean quitar(String idMensaje) {
        return mensajes.removeIf(m -> idMensaje != null && idMensaje.equals(m.idMensaje()));
    }
}
