package com.decokasa.seguimiento.embarques.adapter.in.web;

import com.decokasa.seguimiento.compartido.adapter.in.web.SolicitantesWeb;
import com.decokasa.seguimiento.embarques.application.port.in.GestionarProveedores;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Proveedores del BL (V44, 2026-11-29). Los permisos los decide el caso de uso con el estado vigente en la base. */
@RestController
@RequestMapping("/api/v1/proveedores")
public class ProveedoresController {

    private final GestionarProveedores proveedores;

    public ProveedoresController(GestionarProveedores proveedores) {
        this.proveedores = proveedores;
    }

    public record SolicitudProveedor(@NotBlank @Size(max = 100) String nombre) {
    }

    @GetMapping
    public List<GestionarProveedores.Proveedor> listar(@AuthenticationPrincipal Jwt token) {
        return proveedores.listar(SolicitantesWeb.de(token));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GestionarProveedores.Proveedor crear(@AuthenticationPrincipal Jwt token,
            @Valid @RequestBody SolicitudProveedor solicitud) {
        return proveedores.crear(SolicitantesWeb.de(token), solicitud.nombre());
    }

    @PatchMapping("/{id}")
    public GestionarProveedores.Proveedor renombrar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
            @Valid @RequestBody SolicitudProveedor solicitud) {
        return proveedores.renombrar(SolicitantesWeb.de(token), id, solicitud.nombre());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        proveedores.eliminar(SolicitantesWeb.de(token), id);
    }
}
