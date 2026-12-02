package ar.edu.desarrolloappii.ecommerce.pedido.controller;

import ar.edu.desarrolloappii.ecommerce.pedido.service.BuzonMensajesMuertos;
import ar.edu.desarrolloappii.ecommerce.pedido.service.RelayOutbox;
import ar.edu.desarrolloappii.ecommerce.pedido.service.ReprocesoDlq;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import java.util.Map;

/** Operación de la mensajería, sólo ADMIN: ver la DLQ y forzar el reenvío de pedidos trabados. */
@Path("/admin/mensajeria")
@Produces(MediaType.APPLICATION_JSON)
public class MensajeriaResource {
    @Inject BuzonMensajesMuertos buzon;
    @Inject RelayOutbox reenvio;
    @Inject ReprocesoDlq reproceso;

    @GET
    @Path("/dlq")
    @RolesAllowed("ADMIN")
    public List<BuzonMensajesMuertos.MensajeMuerto> dlq() {
        return buzon.listar();
    }

    /** No espera al timer de 5 s: útil en la demo de "se apagó el broker y volvió". */
    @POST
    @Path("/reenviar")
    @RolesAllowed("ADMIN")
    public Map<String, Integer> reenviar() {
        return Map.of("republicados", reenvio.publicarPendientes());
    }

    /** Reprocesa un mensaje muerto: republica el pedido si todavía espera procesamiento (si no, 409). */
    @POST
    @Path("/dlq/{idMensaje}/reprocesar")
    @RolesAllowed("ADMIN")
    public Map<String, String> reprocesar(@jakarta.ws.rs.PathParam("idMensaje") String idMensaje) {
        var pedido = reproceso.reprocesar(idMensaje);
        return Map.of("idMensaje", idMensaje, "pedido", pedido.getId(), "estado", pedido.getEstado());
    }
}
