package com.decokasa.seguimiento.asistente.application.port.in;

import com.decokasa.seguimiento.asistente.domain.SolicitudLeida;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Resumen de embarque por IA (ADR-0037). La IA lee una sola vez la Orden de Pedido (Solicitud) de cada pedido; al
 * enviar a aprobación, el resumen junta la foto del envío (BL y pedidos) con lo solicitado por cada pedido.
 */
public interface ResumenesDeEmbarque {

    /** Programa la lectura de la Solicitud del pedido y de los pedidos de su último envío (idempotente). */
    void programar(UUID pedidoId, UUID actorId);

    /** Lee las Solicitudes pendientes (tarea en segundo plano). @return lecturas terminadas en esta pasada */
    int procesarPendientes();

    /**
     * Solo Admin y Asistente de Compras, con el pedido visible para la persona (P-13 y país).
     *
     * @return vacío si el pedido todavía no tiene envíos de embarque
     * @throws com.decokasa.seguimiento.compartido.domain.SinPermiso si la persona no tiene esos roles
     */
    Optional<Resumen> consultar(Solicitante solicitante, UUID pedidoId);

    /**
     * @param leyendo alguna Solicitud sigue pendiente de lectura: la pantalla vuelve a consultar
     * @param iaDisponible la IA está activa; si no, solo se muestran BL y pedidos
     */
    record Resumen(int envioNumero, String estadoEnvio, String enviadoPor, Instant enviadoEn, boolean iaDisponible,
            boolean leyendo, List<Bl> bls, List<Pedido> pedidos, List<SolicitudLeida.Cantidad> totales,
            List<String> avisos) {
    }

    record Bl(String codigo, String importadora, LocalDate fechaSalida, LocalDate llegadaEstimada,
            String packingList, int versionPackingList, List<String> pedidos) {
    }

    /**
     * @param anterior pedido creado antes del que se está enviando que viaja en estos BL
     * @param estadoLectura LISTA, PENDIENTE, SIN_SOLICITUD, NO_LEGIBLE o FALLIDA
     */
    record Pedido(UUID id, String numero, String nombre, boolean esEste, boolean anterior, String etapa,
            boolean finalizado, Instant creadoEn, List<String> bls, String estadoLectura, String archivoSolicitud,
            List<SolicitudLeida.Producto> productos, List<SolicitudLeida.Cantidad> totales, List<String> avisos) {
    }
}
