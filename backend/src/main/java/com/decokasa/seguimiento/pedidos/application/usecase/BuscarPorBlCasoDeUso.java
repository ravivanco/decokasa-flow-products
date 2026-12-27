package com.decokasa.seguimiento.pedidos.application.usecase;

import com.decokasa.seguimiento.compartido.application.port.out.PublicadorEventos;
import com.decokasa.seguimiento.compartido.domain.CodigoPais;
import com.decokasa.seguimiento.compartido.domain.DatoInvalido;
import com.decokasa.seguimiento.compartido.domain.NoEncontrado;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import com.decokasa.seguimiento.embarques.application.port.in.EnviosDeEmbarque;
import com.decokasa.seguimiento.flujos.application.port.in.ConsultarDefinicionFlujo;
import com.decokasa.seguimiento.pedidos.application.port.in.BuscarPorBl;
import com.decokasa.seguimiento.pedidos.application.port.out.ConsultaDePedidos;
import com.decokasa.seguimiento.pedidos.domain.ActorVigente;
import com.decokasa.seguimiento.pedidos.domain.Pedido;
import com.decokasa.seguimiento.plazos.application.port.in.CalcularVencimiento;
import com.decokasa.seguimiento.usuarios.application.port.in.ConsultarResponsables;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Búsqueda por BL (2026-11-29). Misma visibilidad que consultar un pedido (P-13 y ADR-0024): cuenta activa con roles y
 * el país del BL asignado hoy. Muestra solo los pedidos del BL que la persona puede consultar. Sin Spring (R2).
 */
public final class BuscarPorBlCasoDeUso implements BuscarPorBl {

    private static final String NO_EXISTE = "No hay un BL con ese código.";

    private final ConsultaDePedidos consultas;
    private final ConsultarDefinicionFlujo flujos;
    private final EnviosDeEmbarque embarques;
    private final ApoyoPedidos apoyo;

    public BuscarPorBlCasoDeUso(ConsultaDePedidos consultas, ConsultarDefinicionFlujo flujos, EnviosDeEmbarque embarques,
            ConsultarResponsables responsables, CalcularVencimiento vencimientos, PublicadorEventos publicador) {
        this.consultas = consultas;
        this.flujos = flujos;
        this.embarques = embarques;
        this.apoyo = new ApoyoPedidos(responsables, vencimientos, publicador);
    }

    @Override
    public Resultado buscar(Solicitante solicitante, CodigoPais pais, String codigo) {
        ActorVigente actor = apoyo.lector(solicitante);
        if (codigo == null || codigo.isBlank()) {
            throw new DatoInvalido("codigo", "Escribe el código del BL.");
        }
        Objects.requireNonNull(pais, "pais");
        // ADR-0024: un BL de un país no asignado no revela que existe.
        if (!actor.veePais(pais)) {
            throw new NoEncontrado(NO_EXISTE);
        }
        EnviosDeEmbarque.BlEncontrado bl = embarques.buscarBl(pais, codigo).orElseThrow(() -> new NoEncontrado(NO_EXISTE));
        List<PedidoDelBl> pedidos = bl.pedidos().stream()
                .map(consultas::porId)
                .flatMap(java.util.Optional::stream)
                .filter(pedido -> actor.veePais(pedido.pais()))
                .map(this::resumen)
                .sorted(Comparator.comparing(PedidoDelBl::numero))
                .toList();
        return new Resultado(bl.codigo(), pais, bl.fechaSalida(), bl.llegadaEstimada(), bl.importadora(), pedidos,
                bl.contenedores());
    }

    private PedidoDelBl resumen(Pedido pedido) {
        String etapa = flujos.porId(pedido.flujoId()).etapa(pedido.etapaActual()).nombre();
        return new PedidoDelBl(pedido.id(), pedido.numero().valor(), pedido.nombre(), pedido.tipoFlujo().name(),
                pedido.etapaActual(), etapa, pedido.finalizado());
    }
}
