package com.decokasa.seguimiento.embarques.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Catálogo de proveedores del BL (V44, 2026-11-29). Solo los activos forman la lista. */
public interface ProveedoresRepositorio {

    record Proveedor(UUID id, String nombre) {
    }

    /** Activos, por nombre. */
    List<Proveedor> activos();

    /** Activo con ese nombre, sin distinguir mayúsculas. */
    Optional<Proveedor> activoPorNombre(String nombre);

    Optional<Proveedor> activoPorId(UUID id);

    /** @throws com.decokasa.seguimiento.compartido.domain.DatoDuplicado si ya hay uno activo con ese nombre */
    void insertar(UUID id, String nombre, Instant ahora);

    /**
     * Cambia el nombre y lo aplica a los BL que usaban el anterior (los envíos ya presentados conservan su foto).
     *
     * @throws com.decokasa.seguimiento.compartido.domain.DatoDuplicado si ya hay otro activo con ese nombre
     */
    boolean renombrar(UUID id, String nuevo, Instant ahora);

    /** Lo quita de la lista; los BL que ya lo usaban lo conservan. */
    boolean desactivar(UUID id, Instant ahora);
}
