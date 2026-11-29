package com.decokasa.seguimiento.asistente.adapter.in.tareas;

import com.decokasa.seguimiento.asistente.application.port.in.ResumenesDeEmbarque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/** ADR-0037: lee en segundo plano las Solicitudes pendientes. Se registra solo por ResumenEmbarqueConfig. */
public final class TareaLecturaSolicitudes {

    private static final Logger LOG = LoggerFactory.getLogger(TareaLecturaSolicitudes.class);

    private final ResumenesDeEmbarque resumenes;

    public TareaLecturaSolicitudes(ResumenesDeEmbarque resumenes) {
        this.resumenes = resumenes;
    }

    @Scheduled(fixedDelayString = "${decokasa.ia.lecturas.intervalo-ms:20000}", initialDelay = 30_000)
    public void ejecutar() {
        try {
            int leidas = resumenes.procesarPendientes();
            if (leidas > 0) {
                LOG.info("Solicitudes leídas para el resumen de embarque: {}", leidas);
            }
        } catch (RuntimeException error) {
            // Sin adjuntar la excepción: podría incluir valores de las filas.
            LOG.warn("No se completó la lectura de Solicitudes; se reintenta en la próxima pasada ({}).",
                    error.getClass().getSimpleName());
        }
    }
}
