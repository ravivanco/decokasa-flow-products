package com.decokasa.seguimiento.asistente.adapter.in.web;

import com.decokasa.seguimiento.asistente.application.port.in.ResumenesDeEmbarque;
import com.decokasa.seguimiento.asistente.domain.SolicitudLeida;
import com.decokasa.seguimiento.compartido.adapter.in.web.SolicitantesWeb;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Resumen de embarque por IA (ADR-0037): {@code GET /pedidos/{id}/resumen-embarque}. 200 con el resumen del último envío,
 * 204 si el pedido todavía no tiene envíos, 403 para quien no es Admin ni Asistente de Compras.
 */
@RestController
@RequestMapping("/api/v1")
public class ResumenEmbarqueController {

    private final ResumenesDeEmbarque resumenes;

    public ResumenEmbarqueController(ResumenesDeEmbarque resumenes) {
        this.resumenes = resumenes;
    }

    public record CantidadRespuesta(String concepto, BigDecimal cantidad) {
    }

    public record ProductoRespuesta(String codigo, String codigoProveedor, String descripcion,
            List<CantidadRespuesta> cantidades) {
    }

    public record BlRespuesta(String codigo, String importadora, String fechaSalida, String llegadaEstimada,
            String packingList, int versionPackingList, List<String> pedidos) {
    }

    public record PedidoRespuesta(UUID id, String numero, String nombre, boolean esEste, boolean anterior,
            String etapa, boolean finalizado, String creadoEn, List<String> bls, String estadoLectura,
            String archivoSolicitud, List<ProductoRespuesta> productos, List<CantidadRespuesta> totales,
            List<String> avisos) {
    }

    public record ResumenRespuesta(int envioNumero, String estadoEnvio, String enviadoPor, String enviadoEn,
            boolean iaDisponible, boolean leyendo, List<BlRespuesta> bls, List<PedidoRespuesta> pedidos,
            List<CantidadRespuesta> totales, List<String> avisos) {
    }

    @GetMapping("/pedidos/{pedidoId}/resumen-embarque")
    public ResponseEntity<ResumenRespuesta> resumen(@AuthenticationPrincipal Jwt token, @PathVariable UUID pedidoId) {
        return resumenes.consultar(SolicitantesWeb.de(token), pedidoId)
                .map(ResumenEmbarqueController::respuesta)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    static ResumenRespuesta respuesta(ResumenesDeEmbarque.Resumen resumen) {
        return new ResumenRespuesta(resumen.envioNumero(), resumen.estadoEnvio(), resumen.enviadoPor(),
                texto(resumen.enviadoEn()), resumen.iaDisponible(), resumen.leyendo(),
                resumen.bls().stream().map(bl -> new BlRespuesta(bl.codigo(), bl.importadora(), texto(bl.fechaSalida()),
                        texto(bl.llegadaEstimada()), bl.packingList(), bl.versionPackingList(), bl.pedidos())).toList(),
                resumen.pedidos().stream().map(p -> new PedidoRespuesta(p.id(), p.numero(), p.nombre(), p.esEste(),
                        p.anterior(), p.etapa(), p.finalizado(), texto(p.creadoEn()), p.bls(), p.estadoLectura(),
                        p.archivoSolicitud(), p.productos().stream().map(ResumenEmbarqueController::producto).toList(),
                        cantidades(p.totales()), p.avisos())).toList(),
                cantidades(resumen.totales()), resumen.avisos());
    }

    private static ProductoRespuesta producto(SolicitudLeida.Producto producto) {
        return new ProductoRespuesta(producto.codigo(), producto.codigoProveedor(), producto.descripcion(),
                cantidades(producto.cantidades()));
    }

    private static List<CantidadRespuesta> cantidades(List<SolicitudLeida.Cantidad> lista) {
        return lista.stream().map(c -> new CantidadRespuesta(c.concepto(), c.cantidad().stripTrailingZeros())).toList();
    }

    private static String texto(Instant instante) {
        return instante == null ? null : instante.toString();
    }

    private static String texto(LocalDate fecha) {
        return fecha == null ? null : fecha.toString();
    }
}
