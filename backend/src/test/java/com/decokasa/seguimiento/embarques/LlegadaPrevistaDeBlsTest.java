package com.decokasa.seguimiento.embarques;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.decokasa.seguimiento.compartido.application.port.out.PublicadorEventos;
import com.decokasa.seguimiento.embarques.application.port.in.GestionarEmbarques;
import com.decokasa.seguimiento.embarques.application.port.out.EmbarquesRepositorio;
import com.decokasa.seguimiento.embarques.application.usecase.EnviosDeEmbarqueCasoDeUso;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 2026-11-29: el cronograma usa la llegada del último BL del pedido. Datos ficticios. */
class LlegadaPrevistaDeBlsTest {

    private final EmbarquesRepositorio repositorio = mock(EmbarquesRepositorio.class);
    private final EnviosDeEmbarqueCasoDeUso casos = new EnviosDeEmbarqueCasoDeUso(repositorio, mock(PublicadorEventos.class));
    private final UUID pedido = UUID.randomUUID();

    private static GestionarEmbarques.Bl bl(String codigo, LocalDate llegada) {
        return new GestionarEmbarques.Bl(UUID.randomUUID(), codigo, llegada == null ? null : llegada.minusDays(35), llegada,
                "AUTOMATICA", 35, 0, false, "LISTO", null, List.of(), List.of(), List.of(), false, null, "DECOKASA");
    }

    @Test void conVariosBlEsLaLlegadaDelUltimo() {
        when(repositorio.blsDelPedido(pedido, false)).thenReturn(List.of(
                bl("BL-1", LocalDate.of(2027, 1, 11)), bl("BL-2", LocalDate.of(2027, 1, 20)), bl("BL-3", LocalDate.of(2027, 1, 6))));

        assertThat(casos.llegadaPrevistaDeBls(pedido)).contains(LocalDate.of(2027, 1, 20));
    }

    @Test void sinBlOConUnBlSinLlegadaNoHayLlegadaPrevista() {
        when(repositorio.blsDelPedido(pedido, false)).thenReturn(List.of());
        assertThat(casos.llegadaPrevistaDeBls(pedido)).isEmpty();

        when(repositorio.blsDelPedido(pedido, false)).thenReturn(List.of(bl("BL-1", LocalDate.of(2027, 1, 11)), bl("BL-2", null)));
        assertThat(casos.llegadaPrevistaDeBls(pedido)).isEmpty();
    }
}
