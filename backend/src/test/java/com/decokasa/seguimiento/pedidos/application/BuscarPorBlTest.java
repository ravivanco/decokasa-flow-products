package com.decokasa.seguimiento.pedidos.application;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.decokasa.seguimiento.compartido.application.port.out.PublicadorEventos;
import com.decokasa.seguimiento.compartido.domain.CodigoPais;
import com.decokasa.seguimiento.compartido.domain.CodigoRol;
import com.decokasa.seguimiento.compartido.domain.DatoInvalido;
import com.decokasa.seguimiento.compartido.domain.NoEncontrado;
import com.decokasa.seguimiento.compartido.domain.SinPermiso;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import com.decokasa.seguimiento.compartido.domain.flujo.ContratoDeEtapa;
import com.decokasa.seguimiento.compartido.domain.flujo.ContratoDeFlujo;
import com.decokasa.seguimiento.embarques.application.port.in.EnviosDeEmbarque;
import com.decokasa.seguimiento.flujos.application.port.in.ConsultarDefinicionFlujo;
import com.decokasa.seguimiento.pedidos.application.port.out.ConsultaDePedidos;
import com.decokasa.seguimiento.pedidos.application.usecase.BuscarPorBlCasoDeUso;
import com.decokasa.seguimiento.pedidos.domain.NucleoFaseDosTest;
import com.decokasa.seguimiento.pedidos.domain.Pedido;
import com.decokasa.seguimiento.plazos.application.port.in.CalcularVencimiento;
import com.decokasa.seguimiento.usuarios.application.port.in.ConsultarResponsables;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Búsqueda por BL (2026-11-29): todos con sesión, solo en sus países asignados. Datos ficticios. */
class BuscarPorBlTest {

    private final ConsultaDePedidos consultas = mock(ConsultaDePedidos.class);
    private final ConsultarDefinicionFlujo flujos = mock(ConsultarDefinicionFlujo.class);
    private final EnviosDeEmbarque embarques = mock(EnviosDeEmbarque.class);
    private final ConsultarResponsables responsables = mock(ConsultarResponsables.class);
    private final BuscarPorBlCasoDeUso caso = new BuscarPorBlCasoDeUso(consultas, flujos, embarques, responsables,
            mock(CalcularVencimiento.class), mock(PublicadorEventos.class));
    private final UUID usuario = UUID.randomUUID();
    private final Solicitante solicitante = new Solicitante(usuario, Set.of(new CodigoRol("logistica")));
    private final Pedido pedido = NucleoFaseDosTest.nuevo();

    @BeforeEach void preparar() {
        ContratoDeFlujo flujo = mock(ContratoDeFlujo.class);
        ContratoDeEtapa etapa = mock(ContratoDeEtapa.class);
        when(etapa.nombre()).thenReturn("Crear solicitud de pedido");
        when(flujo.etapa(1)).thenReturn(etapa);
        when(flujos.porId(any())).thenReturn(flujo);
        when(consultas.porId(pedido.id())).thenReturn(Optional.of(pedido));
    }

    void persona(boolean activa, Set<CodigoPais> paises) {
        when(responsables.estado(usuario)).thenReturn(Optional.of(new ConsultarResponsables.EstadoVigente(
                usuario, activa, Set.of(new CodigoRol("logistica")), paises)));
    }

    void bl(UUID... pedidos) {
        when(embarques.buscarBl(CodigoPais.EC, "bl-001")).thenReturn(Optional.of(new EnviosDeEmbarque.BlEncontrado(
                UUID.randomUUID(), "BL-001", LocalDate.of(2026, 12, 5), LocalDate.of(2027, 1, 11), "DECOKASA", List.of(pedidos))));
    }

    @Test void cualquierRolConElPaisAsignadoVeElBlYSusPedidos() {
        persona(true, Set.of(CodigoPais.EC));
        bl(pedido.id(), UUID.randomUUID()); // el segundo ya no existe: no se inventa

        var resultado = caso.buscar(solicitante, CodigoPais.EC, "bl-001");

        assertThat(resultado.codigo()).isEqualTo("BL-001");
        assertThat(resultado.llegadaEstimada()).isEqualTo(LocalDate.of(2027, 1, 11));
        assertThat(resultado.pedidos()).singleElement().satisfies(p -> {
            assertThat(p.id()).isEqualTo(pedido.id());
            assertThat(p.numero()).isEqualTo(pedido.numero().valor());
            assertThat(p.nombreEtapaActual()).isEqualTo("Crear solicitud de pedido");
        });
    }

    @Test void unBlDeUnPaisNoAsignadoRespondeComoInexistente() {
        persona(true, Set.of(CodigoPais.CO));
        bl(pedido.id());

        assertThatThrownBy(() -> caso.buscar(solicitante, CodigoPais.EC, "bl-001")).isInstanceOf(NoEncontrado.class)
                .hasMessage("No hay un BL con ese código.");
        verify(embarques, never()).buscarBl(any(), any());
    }

    @Test void unCodigoQueNoExisteResponde404YUnoVacio400() {
        persona(true, Set.of(CodigoPais.EC));
        when(embarques.buscarBl(CodigoPais.EC, "BL-NADA")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> caso.buscar(solicitante, CodigoPais.EC, "BL-NADA")).isInstanceOf(NoEncontrado.class);
        assertThatThrownBy(() -> caso.buscar(solicitante, CodigoPais.EC, "  ")).isInstanceOf(DatoInvalido.class);
    }

    @Test void unaCuentaInactivaNoBusca() {
        persona(false, Set.of(CodigoPais.EC));

        assertThatThrownBy(() -> caso.buscar(solicitante, CodigoPais.EC, "bl-001")).isInstanceOf(SinPermiso.class);
    }
}
