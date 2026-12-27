package com.decokasa.seguimiento.archivos.domain;

import com.decokasa.seguimiento.compartido.domain.CodigoError;
import com.decokasa.seguimiento.compartido.domain.ErrorDeDominio;

/** El archivo no es de un formato admitido (ADR-0026 y ADR-0038; código TIPO_ARCHIVO_NO_ACEPTADO, 415 en la API). */
public final class TipoArchivoNoAceptado extends ErrorDeDominio {

    private static final long serialVersionUID = 1L;

    public static final String MENSAJE =
            "Formato no admitido. Sube un PDF, Word, Excel, PowerPoint, CSV, TXT, una imagen JPG o PNG, "
                    + "o un ZIP, RAR o 7Z. No se admiten archivos con macros.";

    public TipoArchivoNoAceptado() {
        super(CodigoError.TIPO_ARCHIVO_NO_ACEPTADO, MENSAJE);
    }
}
