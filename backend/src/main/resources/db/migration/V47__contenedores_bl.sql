-- V47: cuántos contenedores lleva cada BL (ADR-0038; pedido del cliente en la reunión del 2026-12-18). Opcional: no
-- bloquea el envío. El resto de la gestión del embarque queda para una fase 2.
-- La foto de cada envío (envio_embarque_bl, solo inserción) conserva el número presentado, como la importadora (V34);
-- los envíos anteriores quedan sin dato.

alter table embarque_bl add column contenedores smallint;
alter table embarque_bl add constraint embarque_bl_contenedores
    check (contenedores is null or contenedores between 1 and 99);

alter table envio_embarque_bl add column contenedores smallint;
