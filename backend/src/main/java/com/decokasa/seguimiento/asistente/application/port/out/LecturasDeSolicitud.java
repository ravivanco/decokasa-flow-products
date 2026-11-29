package com.decokasa.seguimiento.asistente.application.port.out;

import com.decokasa.seguimiento.asistente.domain.SolicitudLeida;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Lecturas de la Orden de Pedido (V41) y los datos del sistema que necesita el resumen de embarque (ADR-0037). Las
 * consultas de pedidos, adjuntos y envíos son de solo lectura y no deciden permisos: los decide quien llama.
 */
public interface LecturasDeSolicitud {

    /** Solicitud vigente: el último archivo de la etapa 1 del tipo «Solicitud» (o la última hoja de cálculo de esa etapa). */
    Optional<ArchivoSolicitud> solicitudVigente(UUID pedidoId);

    /** Los pedidos del último envío de embarque en el que participa el pedido (incluido él), si hay alguno. */
    List<UUID> pedidosDelUltimoEnvio(UUID pedidoId);

    /** Programa la lectura de ese archivo si todavía no existe (idempotente). */
    void programar(UUID pedidoId, UUID adjuntoId, UUID solicitadaPor, Instant ahora);

    /** Toma pendientes vencidas y las bloquea durante {@code bloqueo} (varias instancias no leen lo mismo). */
    List<Pendiente> tomarPendientes(int limite, Instant ahora, Duration bloqueo);

    void completar(UUID id, SolicitudLeida solicitud, String modelo, long costoMicroUsd, Instant ahora);

    void noLegible(UUID id, String causa, Instant ahora);

    /**
     * Vuelve a pendiente para {@code proximo}. Si {@code cuentaIntento} y se llegó a {@code maxIntentos}, queda FALLIDA.
     */
    void reintentar(UUID id, Instant proximo, boolean cuentaIntento, int maxIntentos, String causa, Instant ahora);

    Optional<Lectura> lectura(UUID adjuntoId);

    Map<UUID, InfoPedido> pedidos(Collection<UUID> ids);

    record ArchivoSolicitud(UUID adjuntoId, String nombre) {
    }

    record Pendiente(UUID id, UUID pedidoId, UUID adjuntoId, UUID solicitadaPor, int intentos) {
    }

    /** @param estado PENDIENTE, LISTA, NO_LEGIBLE o FALLIDA; {@code solicitud} solo en LISTA */
    record Lectura(UUID adjuntoId, String estado, SolicitudLeida solicitud, String causa, Instant actualizadaEn) {
    }

    record InfoPedido(UUID id, String numero, String nombre, String tipoFlujo, Instant creadoEn, int etapaActual,
            String nombreEtapa, boolean finalizado) {
    }
}
