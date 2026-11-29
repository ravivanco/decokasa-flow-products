-- V40: tarifa del modelo económico de OpenAI para el asistente (ADR-0036; cliente, 2026-11-22: «uno económico»).
-- gpt-5-mini, precios estándar por millón de tokens: entrada US$0,25; salida US$2,00; entrada en caché US$0,025.
-- OpenAI no cobra la escritura en caché: se registra al precio de entrada para que el peor caso de la reserva siga
-- siendo conservador. Sin tramo de contexto largo. Nace SIN validar (como V21): un Admin la compara con la página
-- oficial de precios y la valida desde «Asistente IA» antes de activar el asistente. Una tarifa no se corrige: si el
-- precio cambia, se registra otra con su fecha.
insert into precio_modelo_ia (id, modelo, vigente_desde, entrada_micro_usd_mtok, salida_micro_usd_mtok,
                              escritura_cache_micro_usd_mtok, lectura_cache_micro_usd_mtok, fuente, consultado_en,
                              registrado_en)
values ('01a18f30-0000-7000-8000-000000000001', 'gpt-5-mini', date '2026-11-22',
        250000, 2000000, 250000, 25000,
        'https://openai.com/api/pricing/', date '2026-11-22', now());

do $$
begin
    if (select count(*) from precio_modelo_ia where modelo = 'gpt-5-mini' and validado_en is null) <> 1 then
        raise exception 'V40: la tarifa de gpt-5-mini debe nacer sin validar';
    end if;
end $$;
