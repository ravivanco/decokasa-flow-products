package com.decokasa.seguimiento.compartido.domain.flujo;

import com.decokasa.seguimiento.compartido.domain.CodigoRol;
import com.decokasa.seguimiento.compartido.domain.EstimacionDeEtapa;
import com.decokasa.seguimiento.compartido.domain.PlazoDeEtapa;

/**
 * Lo que otro módulo puede leer de una etapa de un flujo (R4: contrato compartido, como los eventos de P-15). Lo
 * implementa el dominio de {@code flujos}; {@code pedidos} lo usa sin conocer ese dominio. Java puro (R1).
 */
public interface ContratoDeEtapa {

    int numero();

    String nombre();

    /** Nulo solo en etapas automáticas, como Fin (S-1). */
    CodigoRol rolResponsable();

    PlazoDeEtapa plazo();

    /** Etapa cuyos archivos revisa esta etapa (P-17); nula si no revisa ninguna. Se declara en los datos del flujo. */
    Integer revisaEtapa();

    /**
     * Etapa de llegada a aduana (ADR-0018): al aprobarla, el pedido registra la llegada. Se declara en los datos del
     * flujo; no se deduce de otras reglas.
     */
    default boolean registraLlegada() {
        return false;
    }

    /**
     * Etapa automática, como Fin (A11 / B12): se completa sola y nadie actúa en ella. Se declara en los datos del
     * flujo.
     */
    default boolean automatica() {
        return false;
    }

    /**
     * Duración de referencia para estimar fechas cuando el plazo no está definido (V25, ADR-0030); nula si no hay
     * ninguna documentada. No es un plazo: no genera vencimientos.
     */
    default EstimacionDeEtapa estimacionDeReferencia() {
        return null;
    }

    /** Etapa donde se gestionan los BL del pedido (V32). */
    default boolean gestionaEmbarques() {
        return false;
    }

    /** Etapa donde se aprueba o rechaza el envío de embarques (V32). */
    default boolean apruebaEmbarques() {
        return false;
    }

    /** Etapa con checklist de documentos configurable (V32). */
    default boolean checklistDocumentos() {
        return false;
    }

    /** Etapa que admite archivos comprimidos ZIP y RAR, además de los formatos de siempre (V42: Codificación). */
    default boolean admiteComprimidos() {
        return false;
    }
}
