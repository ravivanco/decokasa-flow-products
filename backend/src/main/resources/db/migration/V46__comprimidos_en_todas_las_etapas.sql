-- V46: comprimidos (ZIP, RAR y 7Z) en todas las etapas, todas las versiones y países (ADR-0038; pedido del cliente en
-- la reunión del 2026-12-18). Sustituye la restricción de V42 (solo Codificación) cambiando el dato, no el código
-- (ADR-0004). Las etapas de versiones nuevas también los admiten por defecto. Se guardan tal cual, sin abrirlos.

update definicion_etapa set admite_comprimidos = true where not admite_comprimidos;

alter table definicion_etapa alter column admite_comprimidos set default true;
