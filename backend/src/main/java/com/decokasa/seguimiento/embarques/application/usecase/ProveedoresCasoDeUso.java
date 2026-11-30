package com.decokasa.seguimiento.embarques.application.usecase;

import com.decokasa.seguimiento.compartido.application.port.out.Reloj;
import com.decokasa.seguimiento.compartido.domain.CodigoRol;
import com.decokasa.seguimiento.compartido.domain.DatoDuplicado;
import com.decokasa.seguimiento.compartido.domain.DatoInvalido;
import com.decokasa.seguimiento.compartido.domain.NoEncontrado;
import com.decokasa.seguimiento.compartido.domain.SinPermiso;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import com.decokasa.seguimiento.embarques.application.port.in.GestionarProveedores;
import com.decokasa.seguimiento.embarques.application.port.out.ProveedoresRepositorio;
import com.decokasa.seguimiento.usuarios.application.port.in.ConsultarResponsables;
import java.util.List;
import java.util.UUID;

/** Catálogo de proveedores del BL (V44). Permisos con el estado vigente en la base, no con el JWT. Sin Spring (R2). */
public final class ProveedoresCasoDeUso implements GestionarProveedores {

    private static final CodigoRol ADMIN = new CodigoRol("admin");

    private final ProveedoresRepositorio repositorio;
    private final ConsultarResponsables usuarios;
    private final Reloj reloj;

    public ProveedoresCasoDeUso(ProveedoresRepositorio repositorio, ConsultarResponsables usuarios, Reloj reloj) {
        this.repositorio = repositorio;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    @Override
    public List<Proveedor> listar(Solicitante solicitante) {
        vigente(solicitante, false);
        return repositorio.activos().stream().map(p -> new Proveedor(p.id(), p.nombre())).toList();
    }

    @Override
    public Proveedor crear(Solicitante solicitante, String nombre) {
        vigente(solicitante, true);
        String limpio = nombre(nombre);
        if (repositorio.activoPorNombre(limpio).isPresent()) {
            throw new DatoDuplicado("nombre", "Ya hay un proveedor con ese nombre.");
        }
        UUID id = UUID.randomUUID();
        repositorio.insertar(id, limpio, reloj.ahora());
        return new Proveedor(id, limpio);
    }

    @Override
    public Proveedor renombrar(Solicitante solicitante, UUID id, String nombre) {
        vigente(solicitante, true);
        String limpio = nombre(nombre);
        repositorio.activoPorNombre(limpio).filter(otro -> !otro.id().equals(id)).ifPresent(otro -> {
            throw new DatoDuplicado("nombre", "Ya hay un proveedor con ese nombre.");
        });
        if (!repositorio.renombrar(id, limpio, reloj.ahora())) {
            throw new NoEncontrado("El proveedor no existe.");
        }
        return new Proveedor(id, limpio);
    }

    @Override
    public void eliminar(Solicitante solicitante, UUID id) {
        vigente(solicitante, true);
        if (!repositorio.desactivar(id, reloj.ahora())) {
            throw new NoEncontrado("El proveedor no existe.");
        }
    }

    /** Nombre del proveedor tal como lo guarda un BL; valida que exista en la lista (sin distinguir mayúsculas). */
    static String nombre(String valor) {
        String limpio = valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
        if (limpio.length() < 2 || limpio.length() > 100) {
            throw new DatoInvalido("nombre", "El nombre del proveedor debe tener entre 2 y 100 caracteres.");
        }
        return limpio;
    }

    private void vigente(Solicitante solicitante, boolean soloAdmin) {
        var estado = solicitante == null || solicitante.usuarioId() == null ? null
                : usuarios.estado(solicitante.usuarioId()).filter(ConsultarResponsables.EstadoVigente::activo)
                        .filter(e -> !e.roles().isEmpty()).orElse(null);
        if (estado == null) {
            throw new SinPermiso("Tu cuenta no está activa o no tiene roles.");
        }
        if (soloAdmin && !estado.roles().contains(ADMIN)) {
            throw new SinPermiso("Solo la admin gestiona los proveedores.");
        }
    }
}
