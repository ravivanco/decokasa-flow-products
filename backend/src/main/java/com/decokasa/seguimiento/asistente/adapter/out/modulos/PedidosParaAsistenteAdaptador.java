package com.decokasa.seguimiento.asistente.adapter.out.modulos;

import com.decokasa.seguimiento.asistente.application.port.out.PedidosParaAsistente;
import com.decokasa.seguimiento.compartido.domain.NoEncontrado;
import com.decokasa.seguimiento.compartido.domain.SinPermiso;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import com.decokasa.seguimiento.embarques.application.port.in.GestionarEmbarques;
import com.decokasa.seguimiento.pedidos.application.port.in.AutorizarArchivosDePedido;
import com.decokasa.seguimiento.pedidos.application.port.in.ConsultarPedidos;
import com.decokasa.seguimiento.pedidos.application.port.in.VistasDePedido;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lectura del pedido (P-13 y país, ADR-0024) y permiso de descarga por etapa (P-17) desde los puertos de entrada de
 * pedidos. No copia ninguna regla: las decide pedidos con el estado vigente. ADR-0036: añade los BL del pedido desde el
 * puerto de entrada de embarques, con los mismos permisos de la pantalla; si no se pueden leer, el asistente responde
 * sin ellos.
 */
public final class PedidosParaAsistenteAdaptador implements PedidosParaAsistente {

    private static final Logger LOG = LoggerFactory.getLogger(PedidosParaAsistenteAdaptador.class);

    private final ConsultarPedidos consultar;
    private final AutorizarArchivosDePedido autorizar;
    private final GestionarEmbarques embarques;

    public PedidosParaAsistenteAdaptador(ConsultarPedidos consultar, AutorizarArchivosDePedido autorizar) {
        this(consultar, autorizar, null);
    }

    public PedidosParaAsistenteAdaptador(ConsultarPedidos consultar, AutorizarArchivosDePedido autorizar,
            GestionarEmbarques embarques) {
        this.consultar = consultar;
        this.autorizar = autorizar;
        this.embarques = embarques;
    }

    @Override
    public DatosPedido leer(Solicitante solicitante, UUID pedidoId) {
        VistasDePedido.Detalle detalle = consultar.detalle(solicitante, pedidoId);
        VistasDePedido.Resumen resumen = detalle.resumen();
        return new DatosPedido(resumen.id(), resumen.numero(), resumen.pais(), resumen.tipoFlujo().name(),
                resumen.etapaActual(), resumen.nombreEtapaActual(), resumen.finalizado(), detalle.descripcion(),
                detalle.lineaDeTiempo().stream()
                        .map(etapa -> new EtapaPedido(etapa.numero(), etapa.nombre(), etapa.estado().name(),
                                etapa.entrada(), etapa.salida(), etapa.venceEn()))
                        .toList(),
                embarques(solicitante, pedidoId, resumen.numero()));
    }

    private List<EmbarquePedido> embarques(Solicitante solicitante, UUID pedidoId, String numero) {
        if (embarques == null) {
            return List.of();
        }
        try {
            return embarques.consultar(solicitante, pedidoId).bls().stream()
                    .map(bl -> new EmbarquePedido(bl.codigo(), bl.importadora(), bl.fechaSalida(),
                            bl.llegadaEstimada(), bl.estado(),
                            bl.packingList() == null ? null : bl.packingList().version(),
                            bl.packingList() == null ? null : bl.packingList().nombre(),
                            bl.pedidos().stream().map(GestionarEmbarques.PedidoDelBl::numero)
                                    .filter(otro -> !otro.equals(numero)).toList()))
                    .toList();
        } catch (SinPermiso | NoEncontrado sinAcceso) {
            return List.of();
        } catch (RuntimeException error) {
            // Los BL completan la respuesta; un fallo al leerlos no impide consultar el resto del pedido.
            LOG.warn("No se pudieron leer los BL del pedido {} para el asistente: {}", pedidoId,
                    error.getClass().getSimpleName());
            return List.of();
        }
    }

    @Override
    public java.util.Optional<EnvioEmbarque> ultimoEnvio(Solicitante solicitante, UUID pedidoId) {
        if (embarques == null) {
            return java.util.Optional.empty();
        }
        try {
            return embarques.consultar(solicitante, pedidoId).envios().stream()
                    .max(java.util.Comparator.comparingInt(GestionarEmbarques.Envio::numero))
                    .map(envio -> new EnvioEmbarque(envio.numero(), envio.estado(), envio.enviadoPor(),
                            envio.enviadoEn(), envio.filas().stream()
                                    .map(fila -> new BlEnviado(fila.codigo(), fila.importadora(), fila.fechaSalida(),
                                            fila.llegadaEstimada(), fila.nombreArchivo(), fila.version(),
                                            fila.pedidos().stream()
                                                    .map(p -> new PedidoEnBl(p.id(), p.numero())).toList()))
                                    .toList()));
        } catch (SinPermiso | NoEncontrado sinAcceso) {
            return java.util.Optional.empty();
        }
    }

    @Override
    public boolean puedeDescargarEtapa(Solicitante solicitante, UUID pedidoId, int etapa) {
        try {
            autorizar.autorizarDescarga(solicitante, pedidoId, etapa);
            return true;
        } catch (SinPermiso | NoEncontrado sinAcceso) {
            return false;
        }
    }
}
