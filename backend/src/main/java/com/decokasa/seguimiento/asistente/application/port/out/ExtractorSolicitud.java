package com.decokasa.seguimiento.asistente.application.port.out;

import com.decokasa.seguimiento.asistente.domain.SolicitudLeida;
import java.util.Optional;

/**
 * La IA convierte el texto de una Orden de Pedido en productos y cantidades (ADR-0037). Una sola llamada, sin reintentos;
 * el adaptador fija las instrucciones y el esquema de salida.
 */
public interface ExtractorSolicitud {

    /**
     * @throws com.decokasa.seguimiento.asistente.domain.FalloProveedorIA clasificado
     * @throws com.decokasa.seguimiento.asistente.domain.IaNoDisponible si el proveedor no está disponible
     */
    Resultado extraer(String texto, int maxTokens);

    /** @param solicitud vacía si la salida no se pudo interpretar (cortada, rechazada o fuera del esquema) */
    record Resultado(Optional<SolicitudLeida> solicitud, AsistenteIA.Fin fin, AsistenteIA.Consumo consumo,
            String modelo) {
    }
}
