package com.decokasa.seguimiento.asistente.application.port.out;

import com.decokasa.seguimiento.compartido.domain.CodigoPais;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Reglas y datos de pedidos que usa el asistente, por los puertos de entrada de pedidos (R4). */
public interface PedidosParaAsistente {

    /**
     * Datos del pedido si la persona puede verlo hoy (P-13 y país asignado, ADR-0024).
     *
     * @throws com.decokasa.seguimiento.compartido.domain.NoEncontrado si no existe o es de otro país
     * @throws com.decokasa.seguimiento.compartido.domain.SinPermiso si la cuenta está inactiva o sin roles
     */
    DatosPedido leer(Solicitante solicitante, UUID pedidoId);

    /** P-17: la persona puede descargar hoy los archivos de esa etapa del pedido. */
    boolean puedeDescargarEtapa(Solicitante solicitante, UUID pedidoId, int etapa);

    /**
     * ADR-0037: el último envío a aprobación del pedido (foto de sus BL y pedidos), con los permisos de embarques.
     *
     * @return vacío si el pedido no tiene envíos o la persona no los puede ver
     */
    default java.util.Optional<EnvioEmbarque> ultimoEnvio(Solicitante solicitante, UUID pedidoId) {
        return java.util.Optional.empty();
    }

    record EnvioEmbarque(int numero, String estado, String enviadoPor, Instant enviadoEn, List<BlEnviado> bls) {

        public EnvioEmbarque {
            bls = List.copyOf(bls);
        }
    }

    record BlEnviado(String codigo, String importadora, LocalDate fechaSalida, LocalDate llegadaEstimada,
            String packingList, int versionPackingList, List<PedidoEnBl> pedidos) {

        public BlEnviado {
            pedidos = List.copyOf(pedidos);
        }
    }

    record PedidoEnBl(UUID id, String numero) {
    }

    /**
     * Lo que se envía al modelo como datos del pedido. Sin nombres de personas ni observaciones: lo mínimo para
     * responder sobre etapas y estado.
     */
    record DatosPedido(UUID id, String numero, CodigoPais pais, String flujo, int etapaActual,
            String nombreEtapaActual, boolean finalizado, String descripcion, List<EtapaPedido> etapas,
            List<EmbarquePedido> embarques) {

        public DatosPedido {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(numero, "numero");
            Objects.requireNonNull(pais, "pais");
            etapas = List.copyOf(etapas);
            embarques = embarques == null ? List.of() : List.copyOf(embarques);
        }

        /** Sin embarques (pedidos sin BL o pruebas anteriores a ADR-0036). */
        public DatosPedido(UUID id, String numero, CodigoPais pais, String flujo, int etapaActual,
                String nombreEtapaActual, boolean finalizado, String descripcion, List<EtapaPedido> etapas) {
            this(id, numero, pais, flujo, etapaActual, nombreEtapaActual, finalizado, descripcion, etapas, List.of());
        }

        /** Sin descripción: es texto libre del pedido. */
        @Override
        public String toString() {
            return "DatosPedido[id=" + id + ", etapas=" + etapas.size() + "]";
        }
    }

    record EtapaPedido(int numero, String nombre, String estado, Instant entrada, Instant salida, Instant venceEn) {
    }

    /**
     * Un BL del pedido (ADR-0035), sin personas: código, importadora, fechas, estado, versión del Packing List y los
     * otros pedidos que viajan en el mismo BL (ADR-0036: «en qué BL viene cada pedido»).
     */
    record EmbarquePedido(String codigo, String importadora, LocalDate fechaSalida, LocalDate llegadaEstimada,
            String estado, Integer versionPackingList, String nombrePackingList, List<String> otrosPedidos) {

        public EmbarquePedido {
            Objects.requireNonNull(codigo, "codigo");
            otrosPedidos = otrosPedidos == null ? List.of() : List.copyOf(otrosPedidos);
        }
    }
}
