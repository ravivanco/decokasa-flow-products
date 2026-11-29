package com.decokasa.seguimiento.asistente.application.port.out;

import java.util.UUID;

/**
 * Lectura de un archivo para el resumen de embarque (ADR-0037), sin persona que lo pida: la hace el servidor sobre la
 * Solicitud que él mismo eligió. El resultado nunca se entrega a nadie; solo lo extraído.
 */
public interface ArchivosParaResumen {

    /**
     * @throws com.decokasa.seguimiento.compartido.domain.ArchivoNoDisponible si no se puede leer o supera el límite
     * @throws com.decokasa.seguimiento.compartido.domain.NoEncontrado si no existe
     */
    byte[] leer(UUID adjuntoId, long limiteBytes);
}
