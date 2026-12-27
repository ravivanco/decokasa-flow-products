package com.decokasa.seguimiento.pedidos.application.port.in;

import com.decokasa.seguimiento.compartido.domain.CodigoPais;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Búsqueda por BL (pedido de la usuaria, 2026-11-29): cualquier persona con sesión escribe el código de un BL y ve sus
 * fechas y los pedidos que viajan en él, con su cronograma. Solo en los países asignados hoy (ADR-0024): un BL de otro
 * país responde igual que uno inexistente.
 */
public interface BuscarPorBl {

    /**
     * @throws com.decokasa.seguimiento.compartido.domain.NoEncontrado si no hay un BL con ese código en ese país o la
     *     persona no tiene asignado el país
     * @throws com.decokasa.seguimiento.compartido.domain.DatoInvalido si el código no es válido
     */
    Resultado buscar(Solicitante solicitante, CodigoPais pais, String codigo);

    record Resultado(String codigo, CodigoPais pais, LocalDate fechaSalida, LocalDate llegadaEstimada, String importadora,
            List<PedidoDelBl> pedidos, Integer contenedores) {
        public Resultado { pedidos = List.copyOf(pedidos); }
    }

    record PedidoDelBl(UUID id, String numero, String nombre, String tipoFlujo, int etapaActual, String nombreEtapaActual,
            boolean finalizado) {
    }
}
