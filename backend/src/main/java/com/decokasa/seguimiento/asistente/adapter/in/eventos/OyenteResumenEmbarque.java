package com.decokasa.seguimiento.asistente.adapter.in.eventos;

import com.decokasa.seguimiento.asistente.application.port.in.ResumenesDeEmbarque;
import com.decokasa.seguimiento.compartido.domain.eventos.EtapaAprobada;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * ADR-0037: tras aprobar una etapa (salir de la etapa 1 con la Solicitud, o «Enviar a aprobación» en la gestión de BL),
 * programa la lectura de las Solicitudes del pedido y de los pedidos de su último envío. Corre después del commit y en su
 * propia transacción: un fallo aquí nunca deshace ni frena la acción de la persona (el resumen lo vuelve a programar al
 * consultarse).
 */
public class OyenteResumenEmbarque {

    private static final Logger LOG = LoggerFactory.getLogger(OyenteResumenEmbarque.class);

    private final ResumenesDeEmbarque resumenes;

    public OyenteResumenEmbarque(ResumenesDeEmbarque resumenes) {
        this.resumenes = resumenes;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recibir(EtapaAprobada evento) {
        try {
            resumenes.programar(evento.pedidoId(), evento.actor().usuarioId());
        } catch (RuntimeException error) {
            LOG.warn("No se programó la lectura de Solicitudes del pedido {}: {}", evento.pedidoId(),
                    error.getClass().getSimpleName());
        }
    }
}
