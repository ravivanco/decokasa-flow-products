package com.decokasa.seguimiento.asistente.application.usecase;

import com.decokasa.seguimiento.asistente.application.port.in.ResumenesDeEmbarque;
import com.decokasa.seguimiento.asistente.application.port.out.ArchivosParaResumen;
import com.decokasa.seguimiento.asistente.application.port.out.AsistenteIA;
import com.decokasa.seguimiento.asistente.application.port.out.CuentasParaAsistente;
import com.decokasa.seguimiento.asistente.application.port.out.CuentasParaAsistente.EstadoCuenta;
import com.decokasa.seguimiento.asistente.application.port.out.ExtractorSolicitud;
import com.decokasa.seguimiento.asistente.application.port.out.LecturasDeSolicitud;
import com.decokasa.seguimiento.asistente.application.port.out.LecturasDeSolicitud.InfoPedido;
import com.decokasa.seguimiento.asistente.application.port.out.LecturasDeSolicitud.Lectura;
import com.decokasa.seguimiento.asistente.application.port.out.LecturasDeSolicitud.Pendiente;
import com.decokasa.seguimiento.asistente.application.port.out.PedidosParaAsistente;
import com.decokasa.seguimiento.asistente.application.port.out.PedidosParaAsistente.BlEnviado;
import com.decokasa.seguimiento.asistente.application.port.out.PedidosParaAsistente.EnvioEmbarque;
import com.decokasa.seguimiento.asistente.application.port.out.PedidosParaAsistente.PedidoEnBl;
import com.decokasa.seguimiento.asistente.application.port.out.PresupuestoIA;
import com.decokasa.seguimiento.asistente.application.port.out.TextoDeHojas;
import com.decokasa.seguimiento.asistente.domain.FalloProveedorIA;
import com.decokasa.seguimiento.asistente.domain.IaNoDisponible;
import com.decokasa.seguimiento.asistente.domain.LimiteConsumo;
import com.decokasa.seguimiento.asistente.domain.SolicitudLeida;
import com.decokasa.seguimiento.compartido.application.port.out.Reloj;
import com.decokasa.seguimiento.compartido.domain.ArchivoNoDisponible;
import com.decokasa.seguimiento.compartido.domain.CodigoRol;
import com.decokasa.seguimiento.compartido.domain.NoEncontrado;
import com.decokasa.seguimiento.compartido.domain.SinPermiso;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Resumen de embarque por IA (ADR-0037), con los controles de la fase 7:
 * <ul>
 * <li>La IA solo <b>lee</b> la Orden de Pedido, una vez por archivo; lo que sale se guarda y se reutiliza. Lo demás
 * (qué BL, qué pedidos, cuáles son anteriores, sumas y totales) se calcula en código, sin IA.</li>
 * <li>Se envía el texto de la hoja (unos KB), nunca el archivo con sus fotos.</li>
 * <li>Cada lectura pasa por la reserva de presupuesto del asistente a nombre de quien la provocó; sin IA activa, tarifa
 * validada o presupuesto, la lectura espera sin gastar intentos.</li>
 * <li>El flujo del pedido nunca depende de esto: si falla, el resumen muestra BL y pedidos sin el desglose.</li>
 * </ul>
 */
public final class ResumenesDeEmbarqueCasoDeUso implements ResumenesDeEmbarque {

    static final Set<CodigoRol> ROLES = Set.of(new CodigoRol("admin"), new CodigoRol("asistente_compras"));
    static final long LIMITE_BYTES = 30L * 1024 * 1024;
    static final int MAX_TOKENS = 4_000;
    static final int MAX_INTENTOS = 3;
    static final int LOTE = 3;
    static final Duration BLOQUEO = Duration.ofMinutes(10);
    /** Tokens de las instrucciones y del esquema, aproximados por encima para la reserva. */
    static final int TOKENS_FIJOS = 900;

    private final CuentasParaAsistente cuentas;
    private final PedidosParaAsistente pedidos;
    private final LecturasDeSolicitud lecturas;
    private final ArchivosParaResumen archivos;
    private final TextoDeHojas hojas;
    private final ExtractorSolicitud extractor;
    private final PresupuestoIA presupuesto;
    private final ControlesAsistente controles;
    private final Reloj reloj;

    public ResumenesDeEmbarqueCasoDeUso(CuentasParaAsistente cuentas, PedidosParaAsistente pedidos,
            LecturasDeSolicitud lecturas, ArchivosParaResumen archivos, TextoDeHojas hojas,
            ExtractorSolicitud extractor, PresupuestoIA presupuesto, ConfiguracionAsistente configuracion,
            Reloj reloj) {
        this.cuentas = cuentas;
        this.pedidos = pedidos;
        this.lecturas = lecturas;
        this.archivos = archivos;
        this.hojas = hojas;
        this.extractor = extractor;
        this.presupuesto = presupuesto;
        this.controles = new ControlesAsistente(configuracion, presupuesto);
        this.reloj = reloj;
    }

    // ---- Programar -------------------------------------------------------------------------------------------------

    @Override
    public void programar(UUID pedidoId, UUID actorId) {
        Instant ahora = reloj.ahora();
        Set<UUID> ids = new LinkedHashSet<>();
        ids.add(pedidoId);
        ids.addAll(lecturas.pedidosDelUltimoEnvio(pedidoId));
        for (UUID id : ids) {
            lecturas.solicitudVigente(id).ifPresent(s -> lecturas.programar(id, s.adjuntoId(), actorId, ahora));
        }
    }

    // ---- Leer en segundo plano -------------------------------------------------------------------------------------

    @Override
    public int procesarPendientes() {
        Instant ahora = reloj.ahora();
        LocalDate dia = LocalDate.ofInstant(ahora, Reloj.ZONA_ECUADOR);
        Optional<ControlesAsistente.Vigentes> vigentes = controles.evaluar(dia);
        if (vigentes.isEmpty()) {
            // Sin IA activa o sin tarifa validada: las lecturas esperan sin gastar intentos.
            return 0;
        }
        presupuesto.recuperarAbandonadas(ahora);
        int terminadas = 0;
        for (Pendiente pendiente : lecturas.tomarPendientes(LOTE, ahora, BLOQUEO)) {
            if (leer(pendiente, vigentes.get(), dia)) {
                terminadas++;
            }
        }
        return terminadas;
    }

    /** @return true si la lectura quedó terminada (lista o no legible) */
    private boolean leer(Pendiente pendiente, ControlesAsistente.Vigentes vigentes, LocalDate dia) {
        String texto;
        try {
            byte[] contenido = archivos.leer(pendiente.adjuntoId(), LIMITE_BYTES);
            Optional<String> hoja = hojas.texto(contenido, "");
            if (hoja.isEmpty()) {
                lecturas.noLegible(pendiente.id(), "La Solicitud no es un Excel ni un CSV legible.", reloj.ahora());
                return true;
            }
            texto = hoja.get();
        } catch (NoEncontrado | ArchivoNoDisponible noDisponible) {
            lecturas.reintentar(pendiente.id(), reloj.ahora().plus(Duration.ofMinutes(15)), true, MAX_INTENTOS,
                    "El archivo todavía no se pudo leer.", reloj.ahora());
            return false;
        }

        long tokensEntrada = texto.length() / 3L + TOKENS_FIJOS;
        if (tokensEntrada > vigentes.limites().tokensEntradaMax()) {
            lecturas.noLegible(pendiente.id(), "La Solicitud es demasiado grande para leerla.", reloj.ahora());
            return true;
        }
        int maxTokens = Math.min(MAX_TOKENS, vigentes.limites().tokensSalidaMax());
        long maximo = vigentes.tarifa().costoMaximo(tokensEntrada, maxTokens);
        PresupuestoIA.Reserva reserva;
        try {
            reserva = presupuesto.reservar(pendiente.solicitadaPor(), maximo, dia, reloj.ahora());
        } catch (LimiteConsumo | IaNoDisponible sinCupo) {
            lecturas.reintentar(pendiente.id(), reloj.ahora().plus(Duration.ofMinutes(30)), false, MAX_INTENTOS,
                    "Esperando cupo del asistente.", reloj.ahora());
            return false;
        }

        ExtractorSolicitud.Resultado resultado;
        try {
            resultado = extractor.extraer(texto, maxTokens);
        } catch (IaNoDisponible apagada) {
            presupuesto.liberar(reserva, reloj.ahora());
            lecturas.reintentar(pendiente.id(), reloj.ahora().plus(Duration.ofMinutes(30)), false, MAX_INTENTOS,
                    "La IA no está disponible.", reloj.ahora());
            return false;
        } catch (FalloProveedorIA fallo) {
            try {
                if (fallo.causa() == FalloProveedorIA.Causa.LIMITE_GASTO) {
                    presupuesto.desactivar(PreguntarCasoDeUso.MOTIVO_LIMITE_GASTO, reloj.ahora());
                }
            } finally {
                if (fallo.posibleCobro()) {
                    presupuesto.darPorConsumida(reserva, reloj.ahora());
                } else {
                    presupuesto.liberar(reserva, reloj.ahora());
                }
            }
            lecturas.reintentar(pendiente.id(), reloj.ahora().plus(Duration.ofMinutes(15)), true, MAX_INTENTOS,
                    "El proveedor de IA no respondió.", reloj.ahora());
            return false;
        } catch (RuntimeException inesperado) {
            presupuesto.darPorConsumida(reserva, reloj.ahora());
            lecturas.reintentar(pendiente.id(), reloj.ahora().plus(Duration.ofMinutes(15)), true, MAX_INTENTOS,
                    "Error inesperado al leer la Solicitud.", reloj.ahora());
            return false;
        }

        AsistenteIA.Consumo consumo = resultado.consumo();
        long costo = maximo;
        try {
            costo = vigentes.tarifa().costoReal(consumo.entrada(), consumo.salida(), consumo.escrituraCache(),
                    consumo.lecturaCache());
            presupuesto.liquidar(reserva, costo, reloj.ahora());
        } catch (RuntimeException liquidacion) {
            presupuesto.darPorConsumida(reserva, reloj.ahora());
        }
        if (resultado.solicitud().isPresent() && !resultado.solicitud().get().productos().isEmpty()) {
            lecturas.completar(pendiente.id(), resultado.solicitud().get(), resultado.modelo(), costo, reloj.ahora());
            return true;
        }
        if (resultado.solicitud().isPresent()) {
            lecturas.noLegible(pendiente.id(), "No se encontraron productos en la Solicitud.", reloj.ahora());
            return true;
        }
        lecturas.reintentar(pendiente.id(), reloj.ahora().plus(Duration.ofMinutes(15)), true, MAX_INTENTOS,
                "La lectura quedó incompleta.", reloj.ahora());
        return false;
    }

    // ---- Consultar -------------------------------------------------------------------------------------------------

    @Override
    public Optional<Resumen> consultar(Solicitante solicitante, UUID pedidoId) {
        EstadoCuenta cuenta = cuentas.estado(solicitante.usuarioId()).filter(EstadoCuenta::activa)
                .orElseThrow(() -> new SinPermiso("Tu cuenta no está activa."));
        if (cuenta.roles().stream().noneMatch(ROLES::contains)) {
            throw new SinPermiso("El resumen de embarque lo ven Admin y Asistente de Compras.");
        }
        pedidos.leer(solicitante, pedidoId);
        Optional<EnvioEmbarque> envio = pedidos.ultimoEnvio(solicitante, pedidoId);
        if (envio.isEmpty()) {
            return Optional.empty();
        }
        Instant ahora = reloj.ahora();
        boolean ia = controles.evaluar(LocalDate.ofInstant(ahora, Reloj.ZONA_ECUADOR)).isPresent();

        Map<UUID, List<String>> blsPorPedido = new LinkedHashMap<>();
        blsPorPedido.put(pedidoId, new ArrayList<>());
        List<Bl> bls = new ArrayList<>();
        for (BlEnviado bl : envio.get().bls()) {
            for (PedidoEnBl pedido : bl.pedidos()) {
                blsPorPedido.computeIfAbsent(pedido.id(), id -> new ArrayList<>()).add(bl.codigo());
            }
            bls.add(new Bl(bl.codigo(), bl.importadora(), bl.fechaSalida(), bl.llegadaEstimada(), bl.packingList(),
                    bl.versionPackingList(), bl.pedidos().stream().map(PedidoEnBl::numero).toList()));
        }
        Map<UUID, InfoPedido> infos = lecturas.pedidos(blsPorPedido.keySet());
        InfoPedido este = infos.get(pedidoId);

        List<Pedido> lista = new ArrayList<>();
        Map<String, SolicitudLeida.Cantidad> totales = new LinkedHashMap<>();
        List<String> avisos = new ArrayList<>();
        List<String> anteriores = new ArrayList<>();
        boolean leyendo = false;
        for (Map.Entry<UUID, List<String>> entrada : blsPorPedido.entrySet()) {
            InfoPedido info = infos.get(entrada.getKey());
            if (info == null) {
                continue;
            }
            boolean esEste = info.id().equals(pedidoId);
            boolean anterior = !esEste && este != null && info.creadoEn().isBefore(este.creadoEn());
            if (anterior) {
                anteriores.add(info.numero());
            }
            String etapa = info.finalizado() ? "Finalizado"
                    : info.tipoFlujo() + info.etapaActual() + " · " + info.nombreEtapa();
            String estado = "SIN_SOLICITUD";
            String archivo = null;
            List<SolicitudLeida.Producto> productos = List.of();
            List<SolicitudLeida.Cantidad> totalesPedido = List.of();
            List<String> avisosPedido = new ArrayList<>();
            Optional<LecturasDeSolicitud.ArchivoSolicitud> solicitud = lecturas.solicitudVigente(info.id());
            if (solicitud.isPresent()) {
                archivo = solicitud.get().nombre();
                Optional<Lectura> lectura = lecturas.lectura(solicitud.get().adjuntoId());
                if (lectura.isEmpty()) {
                    lecturas.programar(info.id(), solicitud.get().adjuntoId(), solicitante.usuarioId(), ahora);
                    estado = "PENDIENTE";
                } else {
                    estado = lectura.get().estado();
                    if ("LISTA".equals(estado) && lectura.get().solicitud() != null) {
                        SolicitudLeida leida = lectura.get().solicitud();
                        productos = leida.productos();
                        totalesPedido = leida.totalesCalculados();
                        avisosPedido.addAll(leida.avisos());
                        avisosPedido.addAll(leida.avisosDeTotales());
                        for (SolicitudLeida.Cantidad cantidad : totalesPedido) {
                            totales.merge(cantidad.concepto().strip().toLowerCase(Locale.ROOT), cantidad,
                                    (a, b) -> new SolicitudLeida.Cantidad(a.concepto(), a.cantidad().add(b.cantidad())));
                        }
                    } else if (lectura.get().causa() != null) {
                        avisosPedido.add(lectura.get().causa());
                    }
                }
            }
            leyendo |= "PENDIENTE".equals(estado) && ia;
            switch (estado) {
                case "SIN_SOLICITUD" -> avisos.add(info.numero() + " no tiene Orden de Pedido (Solicitud) en la etapa 1.");
                case "NO_LEGIBLE" -> avisos.add("La Solicitud de " + info.numero() + " no se pudo leer como Excel.");
                case "FALLIDA" -> avisos.add("No se pudo leer la Solicitud de " + info.numero() + ".");
                default -> {
                }
            }
            if (!avisosPedido.isEmpty() && "LISTA".equals(estado)) {
                avisos.add(info.numero() + ": " + avisosPedido.size()
                        + (avisosPedido.size() == 1 ? " aviso en su Solicitud." : " avisos en su Solicitud."));
            }
            lista.add(new Pedido(info.id(), info.numero(), info.nombre(), esEste, anterior, etapa, info.finalizado(),
                    info.creadoEn(), List.copyOf(entrada.getValue()), estado, archivo, productos, totalesPedido,
                    List.copyOf(avisosPedido)));
        }
        if (!anteriores.isEmpty()) {
            avisos.add(0, (anteriores.size() == 1 ? "Viaja 1 pedido anterior: " : "Viajan " + anteriores.size()
                    + " pedidos anteriores: ") + String.join(", ", anteriores) + ".");
        }
        if (!ia && lista.stream().anyMatch(p -> !"LISTA".equals(p.estadoLectura())
                && !"SIN_SOLICITUD".equals(p.estadoLectura()))) {
            avisos.add("La IA está apagada: el desglose de cantidades aparecerá cuando Admin la active.");
        }
        EnvioEmbarque datos = envio.get();
        return Optional.of(new Resumen(datos.numero(), datos.estado(), datos.enviadoPor(), datos.enviadoEn(), ia,
                leyendo, List.copyOf(bls), List.copyOf(lista), List.copyOf(totales.values()), List.copyOf(avisos)));
    }
}
