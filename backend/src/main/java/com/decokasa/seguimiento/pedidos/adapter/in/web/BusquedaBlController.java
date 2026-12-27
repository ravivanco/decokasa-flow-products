package com.decokasa.seguimiento.pedidos.adapter.in.web;

import com.decokasa.seguimiento.compartido.adapter.in.web.SolicitantesWeb;
import com.decokasa.seguimiento.compartido.domain.CodigoPais;
import com.decokasa.seguimiento.pedidos.application.port.in.BuscarPorBl;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Búsqueda por BL (2026-11-29): GET /api/v1/pedidos/por-bl?codigo=…&pais=EC. Los permisos los decide el caso de uso. */
@RestController
public class BusquedaBlController {

    private final BuscarPorBl buscar;

    public BusquedaBlController(BuscarPorBl buscar) {
        this.buscar = buscar;
    }

    @GetMapping("/api/v1/pedidos/por-bl")
    public Respuesta porBl(@AuthenticationPrincipal Jwt token, @RequestParam String codigo, @RequestParam CodigoPais pais) {
        BuscarPorBl.Resultado r = buscar.buscar(SolicitantesWeb.de(token), pais, codigo);
        return new Respuesta(r.codigo(), r.pais().name(), r.fechaSalida() == null ? null : r.fechaSalida().toString(),
                r.llegadaEstimada() == null ? null : r.llegadaEstimada().toString(), r.importadora(),
                r.pedidos().stream().map(p -> new Pedido(p.id().toString(), p.numero(), p.nombre(), p.tipoFlujo(),
                        p.etapaActual(), p.nombreEtapaActual(), p.finalizado())).toList(), r.contenedores());
    }

    public record Respuesta(String codigo, String pais, String fechaSalida, String llegadaEstimada, String importadora,
            List<Pedido> pedidos, Integer contenedores) {
    }

    public record Pedido(String id, String numero, String nombre, String tipoFlujo, int etapaActual,
            String nombreEtapaActual, boolean finalizado) {
    }
}
