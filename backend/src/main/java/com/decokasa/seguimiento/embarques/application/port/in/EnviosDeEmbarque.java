package com.decokasa.seguimiento.embarques.application.port.in;

import com.decokasa.seguimiento.compartido.domain.eventos.DatosDelPedido;
import com.decokasa.seguimiento.compartido.domain.eventos.Interviniente;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Lo que necesita el motor de pedidos cuando una transición gestiona embarques. Corre en la transacción de la acción:
 * el movimiento, la foto del envío, la decisión y el historial se confirman o se revierten juntos.
 */
public interface EnviosDeEmbarque {

    /** Sin módulo de embarques: los flujos que no lo usan nunca llegan a llamarlo. */
    EnviosDeEmbarque SIN_EMBARQUES = new EnviosDeEmbarque() {
        @Override public List<String> faltantes(UUID pedidoId) { return List.of(); }
        @Override public List<String> faltantesParaAprobar(UUID pedidoId, UUID actorId) { return List.of(); }
        @Override public void exigirAprobable(UUID pedidoId, UUID actorId) { }
        @Override public void registrarEnvio(DatosDelPedido pedido, int etapa, UUID entradaId, Interviniente actor,
                Instant ahora) { }
        @Override public void aprobar(DatosDelPedido pedido, int etapa, Interviniente actor, Instant ahora) { }
        @Override public void rechazar(DatosDelPedido pedido, int etapa, Interviniente actor, Instant ahora,
                String motivo, List<UUID> blSenalados) { }
    };

    /** Lo que falta para enviar a aprobación: BL vinculados, fecha de salida y Packing List confirmado. */
    List<String> faltantes(UUID pedidoId);

    /** Lo que impide aprobar hoy, en lenguaje de pantalla. Rechazar siempre es posible. */
    List<String> faltantesParaAprobar(UUID pedidoId, UUID actorId);

    /**
     * @throws com.decokasa.seguimiento.compartido.domain.SinPermiso si quien aprueba es quien envió
     * @throws com.decokasa.seguimiento.compartido.domain.RequisitoFaltante si hay una versión nueva sin revisar
     */
    void exigirAprobable(UUID pedidoId, UUID actorId);

    void registrarEnvio(DatosDelPedido pedido, int etapa, UUID entradaId, Interviniente actor, Instant ahora);

    void aprobar(DatosDelPedido pedido, int etapa, Interviniente actor, Instant ahora);

    void rechazar(DatosDelPedido pedido, int etapa, Interviniente actor, Instant ahora, String motivo,
            List<UUID> blSenalados);

    /**
     * Llegada prevista del pedido según sus BL (2026-11-29): la del último BL en llegar, porque el pedido llega completo
     * con él. Vacía si no tiene BL o si alguno todavía no tiene llegada (sin fecha de salida). Para el cronograma.
     */
    default java.util.Optional<java.time.LocalDate> llegadaPrevistaDeBls(UUID pedidoId) {
        return java.util.Optional.empty();
    }

    /**
     * BL de un país por su código (2026-11-29, búsqueda por BL), con los pedidos que viajan en él. Sin permisos: quien
     * llama decide qué pedidos puede ver la persona. Vacío si no existe.
     *
     * @throws com.decokasa.seguimiento.compartido.domain.DatoInvalido si el código no es válido
     */
    default java.util.Optional<BlEncontrado> buscarBl(com.decokasa.seguimiento.compartido.domain.CodigoPais pais,
            String codigo) {
        return java.util.Optional.empty();
    }

    /** @param llegadaEstimada nula si todavía no tiene fecha de salida */
    record BlEncontrado(UUID id, String codigo, java.time.LocalDate fechaSalida, java.time.LocalDate llegadaEstimada,
            String importadora, List<UUID> pedidos, Integer contenedores) {
        public BlEncontrado { pedidos = List.copyOf(pedidos); }
    }
}
