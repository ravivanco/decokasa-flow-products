package com.decokasa.seguimiento.embarques.domain;

import com.decokasa.seguimiento.compartido.domain.DatoInvalido;
import java.time.LocalDate;

/**
 * Llegada estimada de un BL. Automática si hay salida y tránsito de referencia (el dato de la etapa de llegada del
 * flujo: 35 días corridos desde V43, 2026-11-29), pasando al lunes si cae en fin de semana; sin datos, «Llegada por
 * definir». La manual se conserva para BL anteriores, pero la pantalla ya no la pide. Java puro (R1).
 */
public record LlegadaEstimada(LocalDate fecha, Origen origen, Integer transitoDias) {

    public enum Origen {
        AUTOMATICA,
        MANUAL,
        SIN_DATOS
    }

    /**
     * @param manual fecha escrita por la persona; se ignora si pide volver a la estimación automática
     * @param origenPedido AUTOMATICA para volver a calcularla; nulo o MANUAL conserva la fecha manual
     * @param transitoDias tránsito de referencia; nulo si el flujo no lo tiene
     */
    public static LlegadaEstimada resolver(LocalDate salida, LocalDate manual, Origen origenPedido,
            Integer transitoDias) {
        if (manual != null && origenPedido != Origen.AUTOMATICA) {
            if (salida != null && manual.isBefore(salida)) {
                throw new DatoInvalido("llegadaEstimada", "La llegada no puede ser anterior a la salida.");
            }
            return new LlegadaEstimada(manual, Origen.MANUAL, transitoDias);
        }
        if (salida != null && transitoDias != null) {
            return new LlegadaEstimada(alLunes(salida.plusDays(transitoDias)), Origen.AUTOMATICA, transitoDias);
        }
        return new LlegadaEstimada(null, Origen.SIN_DATOS, transitoDias);
    }

    /** Regla del proyecto (requerimientos 4.2): una fecha que cae en sábado o domingo pasa al lunes, también la llegada. */
    static LocalDate alLunes(LocalDate fecha) {
        return switch (fecha.getDayOfWeek()) {
            case SATURDAY -> fecha.plusDays(2);
            case SUNDAY -> fecha.plusDays(1);
            default -> fecha;
        };
    }
}
