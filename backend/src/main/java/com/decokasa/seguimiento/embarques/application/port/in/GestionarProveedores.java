package com.decokasa.seguimiento.embarques.application.port.in;

import com.decokasa.seguimiento.compartido.domain.Solicitante;
import java.util.List;
import java.util.UUID;

/**
 * Proveedores del BL (pedido de la usuaria, 2026-11-29; V44). Los consulta cualquier persona con cuenta activa (para
 * elegirlo en el BL); los crea, cambia y elimina solo la admin, decidido con su estado vigente en la base (lección A1).
 */
public interface GestionarProveedores {

    record Proveedor(UUID id, String nombre) {
    }

    List<Proveedor> listar(Solicitante solicitante);

    Proveedor crear(Solicitante solicitante, String nombre);

    Proveedor renombrar(Solicitante solicitante, UUID id, String nombre);

    void eliminar(Solicitante solicitante, UUID id);
}
