-- V45: retira la tabla respaldo_temporal (V30), el control del almacenamiento temporal en Supabase Storage de la época
-- de Render (ADR-0034). Desde V31 no la usa ningún código y producción está en un servidor propio con Docker Compose
-- (2026-11-29): los documentos van directo a Google Drive. En producción estaba vacía.
drop table if exists respaldo_temporal;
