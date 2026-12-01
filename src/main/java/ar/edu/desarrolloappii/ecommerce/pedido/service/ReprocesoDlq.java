package ar.edu.desarrolloappii.ecommerce.pedido.service;

import ar.edu.desarrolloappii.ecommerce.pedido.domain.Pedido;
import ar.edu.desarrolloappii.ecommerce.pedido.repository.PedidoRepository;
import ar.edu.desarrolloappii.ecommerce.seguridad.domain.ConflictoException;
import ar.edu.desarrolloappii.ecommerce.shared.exception.ContenidoNoProcesableException;
import ar.edu.desarrolloappii.ecommerce.shared.exception.RecursoNoEncontradoException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reproceso manual de un mensaje de la DLQ (Dead Letter Channel + intervención humana).
 *
 * Un mensaje llega a la DLQ tras 3 entregas fallidas. Cuando un ADMIN corrigió la causa, lo puede
 * reprocesar: se republica el pedido ACTUAL de la base (no el cuerpo guardado, que está recortado y
 * puede estar viejo) con un idMensaje nuevo. Sólo tiene sentido si el pedido sigue esperando
 * procesamiento (PENDIENTE o ERROR_ENVIO); si ya avanzó, responde 409 y el mensaje queda como registro.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class ReprocesoDlq {
    private static final Logger LOG = Logger.getLogger(ReprocesoDlq.class.getName());
    private static final Pattern ID_PEDIDO = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F-]{1,36})\"");
    private static final Set<String> ESPERANDO = Set.of("PENDIENTE", "ERROR_ENVIO");

    @Inject BuzonMensajesMuertos buzon;
    @Inject PedidoRepository repositorio;
    @Inject PublicadorPedidos publicador;

    public ReprocesoDlq() { }

    public ReprocesoDlq(BuzonMensajesMuertos buzon, PedidoRepository repositorio, PublicadorPedidos publicador) {
        this.buzon = buzon;
        this.repositorio = repositorio;
        this.publicador = publicador;
    }

    public Pedido reprocesar(String idMensaje) {
        var muerto = buzon.buscar(idMensaje)
                .orElseThrow(() -> new RecursoNoEncontradoException("No hay un mensaje " + idMensaje + " en la DLQ."));
        Matcher m = ID_PEDIDO.matcher(muerto.cuerpo() == null ? "" : muerto.cuerpo());
        if (!m.find()) {
            throw new ContenidoNoProcesableException("El mensaje no trae un pedido reconocible: no se puede reprocesar.");
        }
        Pedido pedido = repositorio.obtener(m.group(1));
        if (pedido == null) {
            throw new ContenidoNoProcesableException("El pedido " + m.group(1) + " no existe: el mensaje sólo queda como registro.");
        }
        if (!ESPERANDO.contains(pedido.getEstado())) {
            throw new ConflictoException("El pedido ya está " + pedido.getEstado() + ": no hace falta reprocesarlo.");
        }
        publicador.publicar(pedido); // idMensaje nuevo; el consumidor es idempotente igual
        buzon.quitar(idMensaje);
        LOG.info("Mensaje " + idMensaje + " de la DLQ reprocesado: pedido " + pedido.getId() + " republicado.");
        return pedido;
    }
}
