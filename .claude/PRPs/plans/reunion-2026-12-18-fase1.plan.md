# Plan: cambios de la reunión del 2026-12-18, fase 1

- **ADR:** `documentos/adr/0038-formatos-ampliados-y-cambios-reunion-2026-12-18.md` (proposed; Richard lo acepta antes de implementar).
- **Requisitos:** `documentos/requerimientos.md` §5, "Pedidos del cliente (reunión del 2026-12-18)".
- **Rama:** `feat/reunion-2026-12-18` desde `develop`, PR hacia `develop`.
- **Quién:** Codex implementa (TDD: prueba primero) y Richard valida en el navegador.
- **Orden:** T1 → T2 → T3. Son independientes; se pueden entregar en PR separados.

---

## T1. Formatos ampliados y comprimidos en todas las etapas

### Backend

1. **`archivos/domain/FormatoArchivo.java`**: agregar
   - `DOCX` (`application/vnd.openxmlformats-officedocument.wordprocessingml.document`, ext. `docx`; tipos declarados: el MIME, `application/zip`, `application/x-zip-compressed`).
   - `DOC` (`application/msword`, ext. `doc`; declarados: `application/msword`, `application/x-ole-storage`).
   - `PPTX` (`application/vnd.openxmlformats-officedocument.presentationml.presentation`, ext. `pptx`; declarados: el MIME y los de ZIP).
   - `PPT` (`application/vnd.ms-powerpoint`, ext. `ppt`; declarados: el MIME y `application/x-ole-storage`).
   - `TXT` (`text/plain`, ext. `txt`; declarados: `text/plain`).
   - `SIETE_Z` (`application/x-7z-compressed`, ext. `7z`; declarados: el MIME y `application/x-7z`), **comprimido = true**.
   - Actualizar `EXTENSIONES` y `EXTENSIONES_CON_COMPRIMIDOS` y el Javadoc (ADR-0038).
2. **`archivos/adapter/out/almacen/VerificadorFormatoEnDisco.java`** (en el `switch`):
   - `DOCX`/`PPTX`: generalizar `esLibroXlsx` para recibir el tipo de contenido principal esperado (`…wordprocessingml.document.main+xml`, `…presentationml.presentation.main+xml`) y el elemento raíz (`document`, `presentation`). Mismas defensas: XML sin DTD, lectura con límite, rechazo de macros (`macroEnabled`, `vbaProject`).
   - OOXML generalizado: además del tipo de contenido y la raíz, recibir los namespaces admitidos (hoy `LIBRO_SML`, línea ~227), con variantes transicional y estricta. Revisar el límite de 4 MiB del XML principal: un `document.xml` legítimo puede pasarlo (subirlo, p. ej. a 32 MiB, solo para DOCX/PPTX).
   - `DOC`: OLE + stream raíz `WORDDOCUMENT`. `PPT`: OLE + stream raíz `POWERPOINT DOCUMENT` (`DirectorioOle` ya normaliza a mayúsculas y conserva espacios).
   - **Macros en OLE (bloqueante, Codex):** `DirectorioOle.streamsRaiz()` excluye los almacenamientos, así que no ve `Macros` ni `_VBA_PROJECT_CUR`. Agregar a `DirectorioOle` un método que devuelva también los nombres de los almacenamientos de la raíz y rechazar si aparece alguno de esos dos.
   - Un DOCX/PPTX cifrado llega como OLE con `EncryptionInfo`/`EncryptedPackage`: aceptarlo igual que `esXlsxCifrado` (excepción documentada en ADR-0038, sin poder distinguir tipo ni macros).
   - `TXT`: `esTexto(archivo, inicio)`, como CSV.
   - `SIETE_Z`: firma `37 7A BC AF 27 1C`.
3. **Migración `V46__comprimidos_en_todas_las_etapas.sql`**:
   ```sql
   -- ADR-0038 (reunión del 2026-12-18): comprimidos en todas las etapas, todas las versiones y países.
   update definicion_etapa set admite_comprimidos = true;
   alter table definicion_etapa alter column admite_comprimidos set default true;
   ```
   V46 y V47 están libres (última: V45) y el control de V42 no se repite (confirmado por Codex).
4b. **Mensajes con la lista de formatos**: `archivos/domain/TipoArchivoNoAceptado.java:12`, `frontend/src/api/formato.ts:165` y `ArchivosEtapa.tsx:274-275`.
4. **Copia a Drive**: el MIME sale de `FormatoArchivo.mime()`; no hace falta cambiar nada más. Confirmar que el visor (`DocumentosPedido`) ofrece **descarga** para los formatos nuevos y no intenta previsualizarlos.
5. **`documentos/api/openapi.yaml`**: actualizar la descripción de formatos admitidos en las rutas de subida y de cargas.

### Frontend

6. Una sola lista: exportar desde `frontend/src/lib/` (p. ej. `formatosArchivo.ts`) `FORMATOS_ACEPTADOS` y `DESCRIPCION_FORMATOS`, y usarla en:
   - `components/pedidos/ArchivosEtapa.tsx:28-30` y `:241-243` (texto "PDF, Excel…").
   - `components/pedidos/SeccionEmbarques.tsx:24` (`EXTENSIONES_ACEPTADAS`).
   - `components/pedidos/ChecklistDocumentos.tsx:9,127`.
   - Con todas las etapas admitiendo comprimidos, `admiteComprimidos` del frontend puede quedar como está (siempre llegará `true`); no quitarlo en este PR.
   - Mantener la lista sincronizada con `FormatoArchivo.EXTENSIONES_CON_COMPRIMIDOS`.

### Pruebas (primero)

- `FormatoArchivoTest`: cada extensión nueva se acepta; `.exe`, `.js`, `.bat`, `.docm`, `.pptm` se rechazan; `.7z` aceptado en una etapa con `admiteComprimidos=true`.
- `VerificadorFormatoEnDiscoTest`: DOCX y PPTX válidos; DOCX con `vbaProject.bin` rechazado; DOCX renombrado a `.pptx` rechazado; DOC/PPT válidos (fixtures pequeños); DOC con macros rechazado; TXT binario rechazado; 7Z por firma.
- `MigracionesIT`: tras V46 ninguna etapa queda con `admite_comprimidos = false`. Además, `MigracionesIT.java:106-107` ya está desactualizado (espera versión 24 y 22 migraciones): con V46 y V47 debe esperar 47 y 45.
- Pruebas existentes que cambian:
  - `ComprimidosEnCodificacionIT.java:16-29` exige que solo Codificación admita comprimidos → sustituir por "todas las etapas".
  - `ComprimidosV42Test.java:43` puede conservar el rechazo con `admiteComprimidos=false` (renombrar la prueba).
  - `FormatosAdr26Test.java:53` rechaza DOC, DOCX y TXT → ahora se aceptan.
  - `Adr26HttpIT.java:172` espera 415 al cargar un TXT → ahora 201/200.
  - `ComprimidosCodificacion.test.tsx:40` exige la lista antigua.
- Frontend: el `accept` de `ArchivosEtapa`, `SeccionEmbarques` y `ChecklistDocumentos` incluye `.docx` y `.zip`.

---

## T2. Contenedores del BL

1. **Migración `V47__contenedores_bl.sql`**:
   ```sql
   -- ADR-0038 (reunión del 2026-12-18): cuántos contenedores lleva el BL. Opcional; el resto del embarque es fase 2.
   alter table embarque_bl add column contenedores smallint;
   alter table embarque_bl add constraint embarque_bl_contenedores check (contenedores is null or contenedores between 1 and 99);
   ```
   **Foto del envío, también en V47** (como `importadora`, V34): `alter table envio_embarque_bl add column contenedores smallint;` con `null` en los envíos anteriores. Lo presentado no cambia si se edita el BL después.
2. **Backend `embarques`**: agregar `contenedores` (Integer, `@Min(1) @Max(99)`, opcional) y propagarlo por:
   - `EmbarquesController.java:45,49` (`SolicitudBl`, `CambioBl`) y la respuesta del BL;
   - `EmbarquesRepositorio.FilaBl`, `GestionarEmbarques`, `GestionarEmbarquesCasoDeUso`;
   - `EmbarquesSql`: lectura y escritura del BL, el `INSERT … SELECT` de la foto (`:374-377`) y su lectura (`:292-302`), y el DTO histórico;
   - `EnviosDeEmbarque.BlEncontrado`, `EnviosDeEmbarqueCasoDeUso`;
   - búsqueda por BL: `BuscarPorBl`, `BuscarPorBlCasoDeUso`, `BusquedaBlController`;
   - resumen: `ResumenesDeEmbarque`, `ResumenesDeEmbarqueCasoDeUso`, `ResumenEmbarqueController`.
   La edición respeta `version` y el bloqueo (`bloqueado_en`) igual que las fechas.
3. **OpenAPI**: campo `contenedores` en los esquemas del BL, de la foto, de la búsqueda y del resumen, y en las solicitudes.
4. **Frontend**: `api/embarques.ts` tiene **tres esquemas de BL y dos tipos de mutación**: agregar el campo (opcional y nullable) en todos. `SeccionEmbarques.tsx`: creación múltiple (`Borrador`), tabla y edición individual. Mostrarlo en `BuscarPorBl.tsx` y en `ResumenEmbarque.tsx` (tiene su propio esquema Zod).
5. **Pruebas (primero)**: crear BL con y sin contenedores; 0 y 100 → 400; editar con versión vieja → 409; BL bloqueado → no se edita; frontend muestra el valor y valida el rango.

---

## T3. «Ver más» en textos cortados

1. Componente pequeño `components/pedidos/TextoExpandible.tsx`: muestra el texto con `line-clamp-N` y `whitespace-pre-wrap`; si el texto desborda (medir `scrollHeight > clientHeight` con un `ref`, y volver a medir con `ResizeObserver` y cuando cambia el texto), muestra un botón "Ver más" / "Ver menos" con `aria-expanded`. Mientras está expandido, «Ver menos» se mantiene visible aunque la medición diga que ya no desborda.
2. Usarlo en:
   - `components/pedidos/DetallePedido.tsx:233` (descripción, 2 líneas).
   - `components/pedidos/CronogramaPedido.tsx:522` (descripción, 4 líneas).
   - `components/pedidos/LineaDeTiempo.tsx:142` solo si ahí también se corta texto que el usuario necesita leer (revisar).
3. **Pendiente de confirmar con Richard**: la usuaria dijo que otro campo se veía "todo en una sola línea". Pedir captura; si es una observación u otro texto sin `whitespace-pre-wrap`, agregarlo.
4. **Pruebas (primero)**: un texto largo muestra "Ver más" y al pulsar lo muestra entero; un texto corto no muestra el botón (en jsdom no hay layout: simular `scrollHeight`/`clientHeight`).

---

## Resultado de la parte A (Claude Code, 2026-12-26)

Rama `feat/reunion-2026-12-18`, creada sobre `chore/retirar-supabase-vercel-render` porque V45 solo está ahí (desde `develop` quedaría un hueco en Flyway). El PR debe entrar después de ese. Sin commit.

- **Compila:** `./gradlew compileJava`, `npm run lint` y `npm run build` sin errores. **Sin pruebas ejecutadas ni escritas** (manual: parte B).
- **T1:** `FormatoArchivo` (DOCX, DOC, PPTX, PPT, TXT, SIETE_Z), `VerificadorFormatoEnDisco` (`esPaqueteOoxml` con record `Ooxml`; DOC/PPT con `sinMacrosOle`), `DirectorioOle.almacenesRaiz`, `TipoArchivoNoAceptado.MENSAJE`, V46. Frontend: `lib/formatosArchivo.ts`, usado por `ArchivosEtapa`, `SeccionEmbarques` (y por él `ChecklistDocumentos`) y `formato.ts`. Los formatos sin vista previa se descargan (`DocumentosPedido`, sin cambios).
- **T2:** V47 (`embarque_bl` y `envio_embarque_bl`), validación 1–99 en `GestionarEmbarquesCasoDeUso.contenedores` (`DatoInvalido`), propagado por puertos, `EmbarquesSql`, controlador, `EnviosDeEmbarque.BlEncontrado` y búsqueda por BL. Frontend: `CampoContenedores` en borradores y `BloqueBl`, columna en la tabla resumen y dato en `BuscarPorBl`.
  - **No incluido:** resumen de embarque con IA (`asistente`, `ResumenEmbarque.tsx`) y OpenAPI (`documentos/`, ignorado por Git).
- **T3:** `TextoExpandible` en `DetallePedido` y `CronogramaPedido`.
- **Pruebas que ya no compilan** (firma de records): `embarques/EmbarquesReglasTest.java:39`, `embarques/LlegadaPrevistaDeBlsTest.java:24`, `pedidos/application/BuscarPorBlTest.java:60`. Más las de T1 listadas arriba.

## Puerta de salida

- `./gradlew check` en verde (cobertura ≥ 80 %, ArchUnit).
- `npm run lint`, `npm run test` y `npm run build` en verde.
- Recorrido en Docker local: subir un `.docx`, un `.pptx` y un `.zip` en una etapa que no sea Codificación; un `.exe` renombrado a `.docx` se rechaza; crear un BL con 3 contenedores y verlo en la búsqueda por BL; descripción larga con "Ver más".
- Actualizar `CLAUDE.md` (estado y conteo de ADR) y la Bitácora.
