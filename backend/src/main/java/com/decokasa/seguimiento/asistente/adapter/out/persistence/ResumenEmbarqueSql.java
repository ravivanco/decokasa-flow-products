package com.decokasa.seguimiento.asistente.adapter.out.persistence;

import com.decokasa.seguimiento.asistente.application.port.out.LecturasDeSolicitud;
import com.decokasa.seguimiento.asistente.domain.SolicitudLeida;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * lectura_solicitud (V41) y las lecturas de sistema del resumen de embarque (ADR-0037): adjuntos de la etapa 1, último
 * envío y datos básicos de los pedidos. Solo lectura fuera de lectura_solicitud; no decide permisos.
 */
@Repository
public class ResumenEmbarqueSql implements LecturasDeSolicitud {

    private final NamedParameterJdbcTemplate sql;
    private final JsonMapper json;

    public ResumenEmbarqueSql(DataSource fuente, JsonMapper json) {
        this.sql = new NamedParameterJdbcTemplate(fuente);
        this.json = json;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ArchivoSolicitud> solicitudVigente(UUID pedidoId) {
        // La Orden de Pedido es una hoja de cálculo de la etapa 1: primero la del tipo «Solicitud», después la más
        // reciente de esa etapa.
        return sql.query("""
                select id, nombre from adjunto
                where pedido_id = :pedido and etapa = 1
                  and (tipo_documento = 'Solicitud' or lower(nombre) like '%.xlsx' or lower(nombre) like '%.csv')
                order by (tipo_documento = 'Solicitud'
                          and (lower(nombre) like '%.xlsx' or lower(nombre) like '%.csv')) desc,
                         (lower(nombre) like '%.xlsx' or lower(nombre) like '%.csv') desc,
                         subido_en desc
                limit 1
                """, new MapSqlParameterSource("pedido", pedidoId),
                (fila, n) -> new ArchivoSolicitud(fila.getObject("id", UUID.class), fila.getString("nombre")))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> pedidosDelUltimoEnvio(UUID pedidoId) {
        return sql.queryForList("""
                with ultimo as (
                    select e.id from envio_embarque e
                    join envio_embarque_bl_pedido v on v.envio_id = e.id
                    where v.pedido_id = :pedido or e.pedido_id = :pedido
                    order by e.enviado_en desc
                    limit 1)
                select distinct pedido_id from envio_embarque_bl_pedido where envio_id in (select id from ultimo)
                """, new MapSqlParameterSource("pedido", pedidoId), UUID.class);
    }

    @Override
    @Transactional
    public void programar(UUID pedidoId, UUID adjuntoId, UUID solicitadaPor, Instant ahora) {
        sql.update("""
                insert into lectura_solicitud (id, pedido_id, adjunto_id, estado, proximo_intento, solicitada_por,
                                               creada_en, actualizada_en)
                values (:id, :pedido, :adjunto, 'PENDIENTE', :ahora, :por, :ahora, :ahora)
                on conflict (adjunto_id) do nothing
                """, new MapSqlParameterSource("id", UUID.randomUUID()).addValue("pedido", pedidoId)
                .addValue("adjunto", adjuntoId).addValue("por", solicitadaPor).addValue("ahora", Timestamp.from(ahora)));
    }

    @Override
    @Transactional
    public List<Pendiente> tomarPendientes(int limite, Instant ahora, Duration bloqueo) {
        return sql.query("""
                update lectura_solicitud set bloqueada_hasta = :hasta, actualizada_en = :ahora
                where id in (
                    select id from lectura_solicitud
                    where estado = 'PENDIENTE' and proximo_intento <= :ahora
                      and (bloqueada_hasta is null or bloqueada_hasta < :ahora)
                    order by proximo_intento
                    limit :limite
                    for update skip locked)
                returning id, pedido_id, adjunto_id, solicitada_por, intentos
                """, new MapSqlParameterSource("ahora", Timestamp.from(ahora))
                .addValue("hasta", Timestamp.from(ahora.plus(bloqueo))).addValue("limite", limite),
                (fila, n) -> new Pendiente(fila.getObject("id", UUID.class), fila.getObject("pedido_id", UUID.class),
                        fila.getObject("adjunto_id", UUID.class), fila.getObject("solicitada_por", UUID.class),
                        fila.getInt("intentos")));
    }

    @Override
    @Transactional
    public void completar(UUID id, SolicitudLeida solicitud, String modelo, long costoMicroUsd, Instant ahora) {
        sql.update("""
                update lectura_solicitud set estado = 'LISTA', contenido = cast(:contenido as jsonb), modelo = :modelo,
                    costo_micro_usd = :costo, causa = null, bloqueada_hasta = null, actualizada_en = :ahora
                where id = :id
                """, new MapSqlParameterSource("id", id).addValue("contenido", aJson(solicitud))
                .addValue("modelo", modelo).addValue("costo", costoMicroUsd).addValue("ahora", Timestamp.from(ahora)));
    }

    @Override
    @Transactional
    public void noLegible(UUID id, String causa, Instant ahora) {
        sql.update("""
                update lectura_solicitud set estado = 'NO_LEGIBLE', causa = :causa, bloqueada_hasta = null,
                    actualizada_en = :ahora
                where id = :id
                """, new MapSqlParameterSource("id", id).addValue("causa", recortar(causa))
                .addValue("ahora", Timestamp.from(ahora)));
    }

    @Override
    @Transactional
    public void reintentar(UUID id, Instant proximo, boolean cuentaIntento, int maxIntentos, String causa,
            Instant ahora) {
        sql.update("""
                update lectura_solicitud set
                    intentos = intentos + :suma,
                    estado = case when :cuenta and intentos + 1 >= :maximo then 'FALLIDA' else 'PENDIENTE' end,
                    proximo_intento = :proximo, bloqueada_hasta = null, causa = :causa, actualizada_en = :ahora
                where id = :id
                """, new MapSqlParameterSource("id", id).addValue("suma", cuentaIntento ? 1 : 0)
                .addValue("cuenta", cuentaIntento).addValue("maximo", maxIntentos)
                .addValue("proximo", Timestamp.from(proximo)).addValue("causa", recortar(causa))
                .addValue("ahora", Timestamp.from(ahora)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Lectura> lectura(UUID adjuntoId) {
        return sql.query("""
                select adjunto_id, estado, contenido::text as contenido, causa, actualizada_en
                from lectura_solicitud where adjunto_id = :adjunto
                """, new MapSqlParameterSource("adjunto", adjuntoId),
                (fila, n) -> new Lectura(fila.getObject("adjunto_id", UUID.class), fila.getString("estado"),
                        deJson(fila.getString("contenido")), fila.getString("causa"),
                        fila.getTimestamp("actualizada_en").toInstant()))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, InfoPedido> pedidos(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<UUID, InfoPedido> resultado = new HashMap<>();
        sql.query("""
                select p.id, p.numero, p.nombre, p.tipo_flujo, p.creado_en, p.etapa_actual, p.finalizado,
                       d.nombre as nombre_etapa
                from pedido p
                left join definicion_etapa d on d.flujo_id = p.flujo_id and d.numero = p.etapa_actual
                where p.id in (:ids)
                """, new MapSqlParameterSource("ids", ids), fila -> {
                    UUID id = fila.getObject("id", UUID.class);
                    resultado.put(id, new InfoPedido(id, fila.getString("numero"), fila.getString("nombre"),
                            fila.getString("tipo_flujo"), fila.getTimestamp("creado_en").toInstant(),
                            fila.getInt("etapa_actual"), fila.getString("nombre_etapa"), fila.getBoolean("finalizado")));
                });
        return resultado;
    }

    private static String recortar(String causa) {
        return causa == null ? null : causa.length() <= 300 ? causa : causa.substring(0, 300);
    }

    String aJson(SolicitudLeida solicitud) {
        Map<String, Object> raiz = new LinkedHashMap<>();
        List<Object> productos = new ArrayList<>();
        for (SolicitudLeida.Producto producto : solicitud.productos()) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("codigo", producto.codigo());
            fila.put("codigoProveedor", producto.codigoProveedor());
            fila.put("descripcion", producto.descripcion());
            fila.put("cantidades", cantidades(producto.cantidades()));
            productos.add(fila);
        }
        raiz.put("productos", productos);
        raiz.put("totales", cantidades(solicitud.totalesDeclarados()));
        raiz.put("avisos", solicitud.avisos());
        return json.writeValueAsString(raiz);
    }

    private static List<Object> cantidades(List<SolicitudLeida.Cantidad> lista) {
        List<Object> salida = new ArrayList<>();
        for (SolicitudLeida.Cantidad cantidad : lista) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("concepto", cantidad.concepto());
            fila.put("cantidad", cantidad.cantidad());
            salida.add(fila);
        }
        return salida;
    }

    SolicitudLeida deJson(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        JsonNode raiz = json.readTree(texto);
        List<SolicitudLeida.Producto> productos = new ArrayList<>();
        for (JsonNode producto : raiz.path("productos")) {
            productos.add(new SolicitudLeida.Producto(producto.path("codigo").asString(),
                    texto(producto.path("codigoProveedor")), texto(producto.path("descripcion")),
                    cantidades(producto.path("cantidades"))));
        }
        List<String> avisos = new ArrayList<>();
        raiz.path("avisos").forEach(aviso -> avisos.add(aviso.asString()));
        return new SolicitudLeida(productos, cantidades(raiz.path("totales")), avisos);
    }

    private static List<SolicitudLeida.Cantidad> cantidades(JsonNode lista) {
        List<SolicitudLeida.Cantidad> salida = new ArrayList<>();
        for (JsonNode fila : lista) {
            if (fila.path("cantidad").isNumber()) {
                salida.add(new SolicitudLeida.Cantidad(fila.path("concepto").asString(),
                        fila.path("cantidad").decimalValue()));
            }
        }
        return salida;
    }

    private static String texto(JsonNode nodo) {
        return nodo == null || nodo.isNull() || nodo.isMissingNode() ? null : nodo.asString();
    }
}
