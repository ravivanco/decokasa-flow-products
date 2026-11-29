package com.decokasa.seguimiento.asistente.adapter.out.modulos;

import com.decokasa.seguimiento.archivos.application.port.in.DescargarArchivo;
import com.decokasa.seguimiento.asistente.application.port.out.ArchivosParaResumen;
import com.decokasa.seguimiento.compartido.domain.ArchivoNoDisponible;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * Lee la Solicitud con el puerto de archivos (local o Drive, con tamaño y huella verificados; ADR-0028). Sin persona: el
 * servidor eligió el archivo, y lo leído solo sirve para extraer productos; nunca se entrega a nadie.
 */
public final class ArchivosParaResumenAdaptador implements ArchivosParaResumen {

    private static final String NO_DISPONIBLE = "La Solicitud no está disponible.";

    private final DescargarArchivo descargar;

    public ArchivosParaResumenAdaptador(DescargarArchivo descargar) {
        this.descargar = descargar;
    }

    @Override
    public byte[] leer(UUID adjuntoId, long limiteBytes) {
        DescargarArchivo.Autorizada autorizada = descargar.delAdjunto(adjuntoId);
        if (autorizada.tamanoBytes() > limiteBytes) {
            throw new ArchivoNoDisponible(NO_DISPONIBLE);
        }
        DescargarArchivo.Contenido contenido = descargar.abrir(autorizada);
        try (InputStream flujo = contenido.flujo()) {
            byte[] datos = flujo.readNBytes(Math.toIntExact(limiteBytes) + 1);
            if (datos.length > limiteBytes) {
                throw new ArchivoNoDisponible(NO_DISPONIBLE);
            }
            return datos;
        } catch (IOException error) {
            throw new ArchivoNoDisponible(NO_DISPONIBLE);
        }
    }
}
