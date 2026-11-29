-- V41: lectura de la Orden de Pedido (Solicitud) por IA para el resumen de embarque (ADR-0037; Richard, 2026-11-22).
-- Una fila por archivo: la IA lee cada Solicitud una sola vez y el resultado (productos y cantidades, en JSON) se
-- reutiliza en todos los envíos donde aparezca el pedido. Si se sube otra Solicitud, es otro archivo y otra lectura.
-- Solo se guarda lo extraído y el costo, nunca el archivo ni el texto enviado.
create table lectura_solicitud (
    id uuid primary key,
    pedido_id uuid not null references pedido (id),
    adjunto_id uuid not null references adjunto (id),
    estado text not null,
    intentos integer not null default 0,
    proximo_intento timestamptz not null,
    bloqueada_hasta timestamptz,
    contenido jsonb,
    modelo text,
    costo_micro_usd bigint,
    causa text,
    -- Quien provocó la lectura: su consumo cuenta en el presupuesto del asistente.
    solicitada_por uuid not null references usuario (id),
    creada_en timestamptz not null,
    actualizada_en timestamptz not null,
    constraint lectura_solicitud_adjunto unique (adjunto_id),
    constraint lectura_solicitud_estado check (estado in ('PENDIENTE', 'LISTA', 'NO_LEGIBLE', 'FALLIDA')),
    constraint lectura_solicitud_contenido check ((estado = 'LISTA') = (contenido is not null)),
    constraint lectura_solicitud_causa check (causa is null or char_length(causa) <= 300)
);

create index lectura_solicitud_pendientes on lectura_solicitud (proximo_intento) where estado = 'PENDIENTE';
create index lectura_solicitud_pedido on lectura_solicitud (pedido_id);
