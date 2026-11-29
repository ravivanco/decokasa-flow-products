package com.decokasa.seguimiento.asistente.application.port.out;

import java.util.Optional;

/**
 * ADR-0037: convierte una hoja de cálculo (.xlsx o .csv) en texto compacto para la IA, sin imágenes ni celdas vacías.
 * Un Excel de 7 MB con fotos queda en unos pocos KB de texto: eso es lo que se envía, nunca el archivo.
 */
public interface TextoDeHojas {

    /** @return vacío si el archivo no es una hoja de cálculo legible */
    Optional<String> texto(byte[] contenido, String nombre);
}
