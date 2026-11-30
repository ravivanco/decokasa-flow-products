-- V44: catálogo de proveedores del BL (pedido de la usuaria, 2026-11-29; decisión del equipo, no del cliente).
--
-- En la gestión de embarques, el dato «Importadora» (V34: DECOKASA o Latinoamérica, fijo) pasa a ser «Proveedor»: una
-- lista que la admin crea, edita y elimina. Empieza con los dos valores de antes. Cada BL guarda el nombre del proveedor
-- elegido (columna embarque_bl.importadora, que conserva su nombre técnico); la foto de cada envío (envio_embarque_bl,
-- solo inserción) conserva el nombre que se presentó. Eliminar un proveedor lo quita de la lista sin tocar los BL que
-- ya lo usaban.

create table proveedor (
    id uuid primary key,
    nombre text not null,
    activo boolean not null default true,
    creado_en timestamptz not null default now(),
    actualizado_en timestamptz not null default now(),
    constraint proveedor_nombre check (char_length(btrim(nombre)) between 2 and 100 and nombre = btrim(nombre))
);
-- El nombre no se repite entre los proveedores de la lista (sin distinguir mayúsculas).
create unique index proveedor_nombre_activo_unico on proveedor (lower(nombre)) where activo;

insert into proveedor (id, nombre) values
    ('01a14000-0000-7000-8000-000000000001', 'DECOKASA'),
    ('01a14000-0000-7000-8000-000000000002', 'Latinoamérica');

-- El BL ya no se limita a los dos códigos fijos; los BL existentes pasan al nombre del proveedor.
alter table embarque_bl drop constraint embarque_bl_importadora;
update embarque_bl set importadora = 'Latinoamérica' where importadora = 'LATINOAMERICA';
alter table embarque_bl add constraint embarque_bl_importadora check (importadora is null or char_length(importadora) <= 100);
