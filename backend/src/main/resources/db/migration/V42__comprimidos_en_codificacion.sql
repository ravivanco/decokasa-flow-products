-- V42: ZIP y RAR en Codificación (pedido de la usuaria, 2026-11-29; decisión del equipo, no del cliente).
--
-- Atributo genérico de etapa (ADR-0004: las reglas viven en la definición del flujo, no en el código). Solo las etapas
-- de Codificación (A2 y B3, en todas las versiones y países) admiten archivos comprimidos; el resto conserva los
-- formatos de ADR-0026 (PDF, Excel, CSV, JPG y PNG). Los comprimidos se guardan tal cual: el servidor comprueba que
-- sean ZIP o RAR de verdad, pero no los abre ni revisa lo que contienen. Mismo límite de 100 MiB.

alter table definicion_etapa add column admite_comprimidos boolean not null default false;

update definicion_etapa e set admite_comprimidos = true
from definicion_flujo f
where f.id = e.flujo_id and e.nombre = 'Codificación'
  and ((f.tipo_flujo = 'A' and e.numero = 2) or (f.tipo_flujo = 'B' and e.numero = 3));

do $$
begin
    if (select count(*) from definicion_etapa where admite_comprimidos) = 0 then
        raise exception 'V42: no se encontró ninguna etapa de Codificación para admitir comprimidos';
    end if;
end $$;
