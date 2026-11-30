-- V43: tránsito de 35 días corridos (pedido de la usuaria, 2026-11-29; decisión del equipo, no del cliente).
--
-- La llegada de cada BL se calcula sola al guardar su fecha de salida: salida + 35 días corridos, y si cae en sábado o
-- domingo pasa al lunes. La misma duración es la referencia de la etapa de llegada (Aduana) para estimar el cronograma
-- (ADR-0030), así BL y cronograma no se contradicen. Sustituye los 45 días de la calculadora original. No es un plazo
-- ni genera alertas. Las planificaciones originales ya guardadas no cambian (son de solo inserción).

alter table definicion_etapa drop constraint definicion_etapa_estimacion_fuente;
alter table definicion_etapa add constraint definicion_etapa_estimacion_fuente
    check (estimacion_fuente in ('CALCULADORA_ORIGINAL', 'REQUERIMIENTOS_4_5', 'DECISION_2026_11_29'));

update definicion_etapa
set estimacion_cantidad = 35, estimacion_fuente = 'DECISION_2026_11_29'
where registra_llegada and estimacion_tipo = 'DIAS_CORRIDOS' and estimacion_cantidad = 45;
