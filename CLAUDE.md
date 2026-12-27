# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Proyecto

Web interna de DECOKASA S.A.S. para mover cada pedido de importación por etapas (Ecuador ↔ China), con responsable, plazo, check ✓/✗, observaciones, archivos en Google Drive y alertas por Gmail. Hay dos flujos: **A** (pedido de Ecuador, 11 etapas) y **B** (pedido propuesto por China, 12 etapas). Primero se implementa Ecuador; Colombia viene después.

## Fuentes de verdad

- `documentos/requerimientos.md` — requisitos, transiciones por etapa (secciones 4.4 y 4.5) y respuestas del cliente (sección 5). Si un requisito cambia, se actualiza aquí antes que el código.
- `documentos/manual-paso-a-paso.md` — orden de trabajo por fases (0 a 8), la skill de cada paso y la puerta de salida de cada fase. Seguirlo en orden.
- `.claude/PRPs/prds/` y `.claude/PRPs/plans/` — PRD y planes por fase (los usan `/ecc:prp-plan` y `/ecc:prp-implement`).
- `documentos/adr/` — decisiones de arquitectura (33 ADR; 0033, recuperación y cambio de contraseña, accepted por el equipo el 2026-10-27; 0032, avisos y correos de etapa, accepted por el equipo el 2026-10-27; 0031, avisos de etapa calculados, superseded en parte por 0032; 0030, estimación de la llegada con duraciones de referencia y planificación original, accepted por el equipo el 2026-10-26; 0029, Inicio con estadísticas y alertas, accepted por el equipo el 2026-10-26; 0028, documentos desde DECOKASA con Drive como almacén, accepted por el equipo el 2026-10-26; 0027, carpetas por pedido, autor y día, accepted por el equipo el 2026-10-26, sustituye la organización de 0026, cuyos formatos siguen vigentes; los demás, contados el 2026-10-24: 8 accepted por el cliente (0001–0003, 0005–0009); 14 accepted por el equipo (0004, 0010, 0011, 0014 provisional, 0015–0018, 0020–0023 solo para el piloto de IA de la fase 7, 0024, acceso por país, con detalles pendientes de revisión por Codex, y 0026, una carpeta de Drive por usuario y formatos cerrados, sin verificar); 1 superseded, 0025 (carpetas por país, pedido, rol y persona; se conserva para copias ya empezadas); 1 mixto, 0012, con las transacciones accepted por el equipo y el outbox proposed; y 2 proposed, 0013 y 0019 (habilitación por definición, pendiente de revisión por Codex y de aceptación por Richard). ADR-0004, motor por datos, se aceptó como decisión del equipo el 2026-10-15. El estado de cada uno está en su `README.md`). `documentos/diagramas/` — diagramas Mermaid.
- `documentos/arquitectura.md` (módulos y reglas R1–R9), `documentos/api/openapi.yaml` (contrato) y `documentos/modelo-datos.md` (tablas) — diseño técnico de la fase 0. El código los sigue; si hay que apartarse, se registra en un ADR.
- `documentos/diseno/DESIGN.md` — colores, tipografía, tokens y componentes base. `documentos/auditoria-demo.md` — qué se reutiliza del demo y hallazgos de calidad (Q) y seguridad (S).
- `documentos/epicas-historias-jira.docx` — 8 épicas y 32 historias, ya cargadas a mano en Jira.
- Las marcas [P] (propuesta) y ⏸ (pendiente del cliente) de los documentos no son requisitos confirmados.

## Estado actual

- Fase 0 (documentación): integrada en `develop` mediante el PR #1. La fase 1 se trabaja en la rama `fase-1-base-acceso`.
- `frontend/` partió del demo de Google AI Studio. Desde el paso 1.8 el acceso usa la API real, y desde el paso 2.5 (2026-10-15, sin verificar) también pedidos, bandeja, acciones A1–A4, archivos, observaciones, reasignación e historial (`src/components/pedidos/`, `src/api/pedidos.ts`). Las pantallas del demo de fases posteriores siguen sin ruta.
- `backend/` tiene el esqueleto (paso 1.3): Spring Boot 4.1.1, Java 21, Gradle 9.7.1 (wrapper con sha256), paquete `com.decokasa.seguimiento`. Hay `compartido` (errores del contrato, `CodigoRol`, `CodigoPais`, puerto `Reloj`, manejador RFC 9457) y `configuracion` (`/api/v1/salud` y `SeguridadWebConfig`: JWT, CORS, `Origin` y cabeceras; el login y la gestión de usuarios están en `usuarios`, paso 1.7). Las reglas R1–R4 y R9 se verifican con ArchUnit (`arquitectura/ReglasArquitecturaTest`). Migración Flyway `V1__usuarios_roles_paises.sql` (paso 1.5): `pais`, `rol`, `rol_permiso`, `usuario`, `usuario_rol` (uno o varios roles, decisión del equipo), `usuario_pais` y `token_renovacion`; siembra EC, CO y los 7 roles, sin usuarios. La prueban `MigracionesIT` (Testcontainers). Login y gestión de usuarios y roles: paso 1.7 (ver más abajo).
- `docker-compose.yml` levanta PostgreSQL 17, el backend (`backend/Dockerfile`, JRE 21 sin root) y el frontend (`frontend/Dockerfile`: build de Vite servido por nginx, que envía `/api` al backend con `frontend/nginx.conf`) (paso 1.4). Las variables están en `.env.example`; los valores locales, en `.env` (ignorado por Git).
- Frontend: Vitest + Testing Library + MSW configurados (paso 1.2); TypeScript en modo `strict`; shadcn/ui inicializado con los tokens de `DESIGN.md` en `src/index.css` y componentes en `src/components/ui/`. Todavía no hay Playwright.
- Backend: pruebas JUnit 5 (pasos 1.3 y 1.5) con MockMvc, ArchUnit y Testcontainers (`AplicacionArrancaIT`, `MigracionesIT`); cobertura JaCoCo ≥ 80 % en `./gradlew check`.
- **Paso 1.6 terminado (2026-10-12): pruebas escritas antes de implementar, en rojo a propósito.** Las 82 pruebas anteriores del backend y las 37 del frontend pasan; las 124 nuevas del backend y las 38 del frontend fallan porque la funcionalidad no existe todavía. Las clases de `usuarios` son esqueletos que lanzan `UnsupportedOperationException("Pendiente: paso 1.7")`, y `frontend/src/rutas.tsx` declara rutas sin pantallas. Desde el paso 1.7 el backend está en verde; `npm run test` sigue en rojo hasta el paso 1.8.
- `Origin` ausente o no permitido en `/auth/renovar` y `/auth/cerrar-sesion` → 403 (aprobado el 2026-10-13, ADR-0002).
- **Paso 1.7 terminado (2026-10-13): backend de usuarios implementado.** `./gradlew check` en verde con 298 pruebas (226 iniciales, 17 de la corrección A1, 2 de la A2, 4 de la A4, 5 de la revalidación tras releer, 9 de los duplicados de M2, 32 de la versión D10 y 3 de N1; última ejecución: 2026-10-13) y 95 % de cobertura de líneas. Incluye:
  - dominio y casos de uso de `usuarios`, con la transacción fuera del núcleo (`usuarios/config/Transacciones`, ADR-0012);
  - JPA sobre V1;
  - seguridad: BCrypt (máximo 72 bytes), JWT HS256 de 15 minutos con `roles`, cookie de renovación D3b con rotación y límite de 8 horas, bloqueo de 15 minutos tras 5 fallos, `Origin` y CORS con 403 en formato `Problema`;
  - controladores de `/auth`, `/usuarios` y `/roles`;
  - cargador de usuarios iniciales desde `backend/semilla/*.local.json` (ignorado por Git; ejemplo en `usuarios.ejemplo.json`; ADR-0015).
  
  El backend exige `JWT_SECRETO`, que está en el `.env` local. El frontend quedó en verde en el paso 1.8 (ver más abajo).
- **Revisión de seguridad del paso 1.7 (`/ecc:springboot-security`, 2026-10-13).** Encontró 1 hallazgo alto, 7 medios, 4 bajos y 2 informativos. El detalle está en el informe del paso 1.7.
  - **Corregido: A1.** La administración de usuarios y roles se decide con el estado actual del solicitante en la base (activo, con roles y con `admin`), no solo con los roles del JWT (`usuarios/application/usecase/Autorizacion`).
    - Un JWT anterior no administra si el solicitante está desactivado o ya no tiene `admin` (403).
    - Si la cuenta sigue activa con otros roles, renueva con esos roles; una cuenta desactivada o sin roles no renueva.
    - Un admin recién nombrado debe renovar para que su JWT incluya `admin`.
    - El cargador de arranque usa `CrearUsuarioCasoDeUso.paraCargaInicial`, que no es un bean ni lo usa ningún controlador.
    - **Aprobado por Richard (2026-10-13):** 403 `SIN_PERMISO`, y no 401, para esa operación administrativa.
  - **Corregido: A2.** La renovación consume el token de forma atómica (`TokenRenovacionRepositorio.consumir`, `UPDATE … WHERE revocado_en IS NULL`). Dos renovaciones simultáneas con el mismo token ya no emiten dos sucesores: una responde 200 y la otra cuenta como reutilización (401 y se revoca la familia).
    - Sin margen de reutilización; el límite de 8 h no cambia.
    - Lo prueba `RenovacionConcurrenteIT` con PostgreSQL e hilos concurrentes.
  - **Corregido: A4.** El login cuenta los fallos sobre la fila del usuario bloqueada y releída (`UsuarioRepositorio.buscarParaActualizar`, `SELECT … FOR UPDATE`). Los intentos simultáneos de una cuenta esperan su turno, ninguno se pierde en un conflicto (antes respondían 500) y, en cuanto uno bloquea la cuenta, los siguientes reciben 423.
    - La política D2 no cambia: 5 fallos, 15 minutos.
    - BCrypt se calcula antes de bloquear la fila.
    - Lo prueba `IntentosConcurrentesIT`: 8 logins fallidos a la vez dan 5 respuestas 401 y 3 respuestas 423, y queda guardado `intentos_fallidos = 5`.
    - D2 sin cambios (confirmado por Richard el 2026-10-13): los 5 fallos responden 401, el 5.º bloquea y durante el bloqueo se responde 423.
    - Tras releer la fila, el login revalida que la cuenta esté activa y tenga roles, y emite el JWT con los roles releídos. Si el hash de la contraseña cambió entre la lectura y la relectura, vuelve a comparar con el vigente. No existe función de cambio de contraseña.
  - **Corregido: M2, solo la parte de duplicados.** Dos altas o ediciones simultáneas con el mismo correo, usuario o teléfono ya no responden 500: la base guarda una y la otra recibe 409 `DUPLICADO` con `errores[0].campo`, sin detalles de SQL.
    - `UsuarioJpaRepositorio.guardar` usa `saveAndFlush`, y `RestriccionesUnicasUsuario` traduce solo `usuario_correo_unico`, `usuario_usuario_unico` y `usuario_telefono_unico` (SQLState 23505). Cualquier otro error de integridad no se convierte en `DUPLICADO`.
    - Lo prueba `AltasConcurrentesIT`.
  - **Corregido: M2, versión de usuarios (D10, aprobado por Richard el 2026-10-13; `openapi.yaml` 0.5.0).**
    - `Usuario.version` va en las respuestas de usuario y de sesión.
    - `PATCH /usuarios/{id}` exige `version`. Si ya no es la vigente: 409 `VERSION_DESACTUALIZADA`, sin cambios ni revocación de sesiones. Si la versión falta o no es válida, o el cuerpo solo trae `version`: 400.
    - La edición bloquea y relee la fila y compara la versión antes de cambiar nada.
    - Los contadores del login (`intentos_fallidos` y `bloqueado_hasta`) están fuera de la versión: `updatable = false` y `UsuarioDatos.guardarIntentos`. El login no cambia la versión y una edición no pisa los contadores.
    - Lo prueban `VersionUsuarioIT`, `EdicionConcurrenteIT` y `UsuarioJpaRepositorioIT`.
  - **Corregido: N1 (revisión final).** El interbloqueo previsto entre desactivar y renovar no ocurre (Hibernate usa `FOR NO KEY UPDATE`). La prueba con orden forzado sí encontró otro fallo: un token sucesor podía quedar vigente en una cuenta desactivada, o la renovación entregar una sesión durante la desactivación.
    - La renovación ahora bloquea al usuario antes de tocar sus tokens; desactivación, login y renovación siguen el mismo orden (primero el usuario).
    - Lo prueba `DesactivarMientrasRenuevaIT`, con orden forzado y estado final sin tokens vigentes.
  - **Corregidos en el paso 1.8:** A3 (renovaciones coordinadas entre pestañas) y M4 (CSP del frontend).
  - **Pendientes, sin corregir:** M1 (límite por IP), M2 (**versionado de roles**, pendiente explícito de D10), M3 (contraseña temporal común), B1 a B4, I1 e I2.
- **Paso 1.8 terminado (2026-10-13): frontend de acceso.** `npm run test` con 132 pruebas en verde; `npm run lint` y `npm run build` sin errores. También se verificó en el navegador contra Docker con usuarios ficticios. Detalle en `.claude/PRPs/reports/fase-1-paso-1.8-report.md`.
  - **Sesión (D3b):** login con correo, usuario o teléfono. El token de acceso vive solo en memoria (`auth/coordinadorSesion.ts` y `auth/SesionProvider.tsx`); la sesión se recupera, renueva y cierra con la cookie `HttpOnly`. Ante un 401 se renueva una vez y se repite la llamada.
  - **A3:** una sola renovación por pestaña; entre pestañas se serializan con `navigator.locks` y el cierre se avisa por `BroadcastChannel`.
  - **Rutas (`rutas.tsx`):** `/login`; con sesión, `/inicio` (dashboard vacío por rol); solo admin, `/usuarios` y `/roles`, con "Sin permiso" para los demás roles. Se protege por el rol `admin` porque los permisos por rol todavía no están definidos.
  - **Datos:** TanStack Query en `api/consultas.ts`; formularios con React Hook Form y Zod. El `PATCH` de usuarios envía `version` y solo los campos cambiados. Ante un 409 `VERSION_DESACTUALIZADA` no reenvía nada ("Cargar datos actuales"), y un 409 `DUPLICADO` se muestra en su campo.
  - **M4:** CSP y `Permissions-Policy` en `frontend/nginx.conf`, y Zod en modo `jitless` (`lib/configurarZod.ts`).
  - **`VITE_API_URL`:** documentada en `frontend/.env.example`. Vacía, la API es `/api/v1` en el mismo origen (recomendado).
  - **Demo retirado:** la contraseña demo, los usuarios, los ingresos rápidos y el cambio de rol (S1, S2), y `HelpView` y `translations` (`test/sin-demo.test.ts` lo vigila).
  - **Base local:** tiene los 6 usuarios ficticios de `usuarios.ejemplo.json`, cargados con la semilla (`backend/semilla/usuarios.local.json`, ignorado por Git).
- **Nuevo manual (`documentos/manual-paso-a-paso.docx`, 2026-10-13):** cada fase tiene una parte A (Claude Code codifica, sin escribir, ejecutar ni modificar pruebas) y una parte B (Codex prueba y verifica). El antiguo paso 1.8 equivale a los pasos 1.4 y 1.5 de la fase 1, parte A.
- **Paso 1.4 de la parte A (2026-10-14), completado sobre el trabajo del antiguo 1.8. Sin pruebas ni builds: los hace Codex en la parte B.**
  - **Errores de API:** `api/cliente.ts` convierte la falta de red en `ErrorApi` `SIN_CONEXION` (estado 0) y una respuesta fuera del contrato en `RESPUESTA_INVALIDA`. `api/mensajes.ts` da los textos comunes (sin conexión, 403).
  - **Rutas:** `components/ErrorRuta.tsx` es el `errorElement` de las rutas.
  - **Reintentos (`main.tsx`):** las consultas solo reintentan sin red o ante 5xx.
  - **Renovación:** solo un 401 o 403 cierra la sesión; con la sesión abierta, un fallo de red no la cierra y llega a la pantalla.
  - **Conflicto de versión:** el formulario de usuarios recarga el usuario solo y ofrece "Cargar datos actuales" (descarta lo escrito) o "Reaplicar mis cambios" (solo los campos cambiados sobre los datos vigentes, avisando si otra persona tocó los mismos). Nunca reenvía; guarda la persona.
- **Paso 1.5 de la parte A (2026-10-14), completado sobre el trabajo del antiguo 1.8. Sin pruebas ni builds: los hace Codex en la parte B.** La fase 1 no está completa hasta que Codex cierre la parte B y Richard la valide.
  - El dashboard (`components/dashboards/DashboardRol.tsx`) marca como "Provisional" (⏸, `requerimientos.md` §5) los paneles de `asistente_china` y `consulta`: solo consulta de pedidos, sin acciones ni permisos.
  - El resto del paso ya estaba hecho: pantallas `/login`, `/inicio`, `/usuarios` y `/roles`; retiro del demo; pedidos sin ruta; shadcn con los tokens de `DESIGN.md`; CSP.
- **Fase 7, paso 7.4 de la parte A (2026-10-22), sin pruebas, builds ni llamadas; sin verificar.** Módulo `asistente` (puerto `AsistenteIA`, adaptador `ClaudeAsistenteIA` con el SDK `com.anthropic:anthropic-java`, solo `.apiKey()` con `DECOKASA_CLAUDE_API_KEY`), migración V20 (`conversacion_ia`, `mensaje_ia`, `consulta_ia`) y rutas para abrir, listar y leer conversaciones. **Ninguna ruta llama al modelo hasta el paso 7.5** (presupuesto y controles). `IA_HABILITADA=false` y documentos reales bloqueados. Detalle: plan de la fase 7, "Resultado del paso 7.4".
- **Documentos ADR-0028, parte A (2026-10-26), compilado sin pruebas ni recorrido real.** `GET /archivos/{id}/contenido` sirve el local o transmite desde Drive (ID persistido, OAuth central, tamaño y SHA-256 verificados; 503 si Google falla); `GET /pedidos/{id}/documentos` con presentaciones, disponibilidad y `puedeAbrir`; P-17 ampliada a lo presentado para quien actúa en la etapa actual; visor de PDF/imágenes y descarga de Excel/CSV en el frontend, sin enlace de Drive. Detalle: `documentos/entrega-documentos-adr28-parte-a.md`.
- **Inicio, alertas y detalle ADR-0029, parte A (2026-10-26), compilado sin pruebas; SQL comprobado en la base restaurada, pantallas sin recorrer.** `GET /estadisticas/pedidos` (agregados por países vigentes, año/fechas y flujo) y `GET /alertas` (`MIAS` por P-06, `TODAS` solo admin) en `pedidos` (`EstadisticasConfig`); `DocumentoPedido.vigente` y `entradaEn`. Aclaración aprobada (OpenAPI 0.24.0-borrador): el Inicio, común a todos los roles, muestra filtros, indicadores y gráficos; «Mi trabajo» y «Alertas y retrasos» pasaron a Mi bandeja (`/alertas` redirige a `/bandeja#alertas`) y la cabecera tiene una campana con el contador. Detalle reordenado con documentos vigentes destacados. Detalle y prompt: `documentos/entrega-inicio-adr29-parte-a.md`.
- **Cronograma ADR-0030, parte A (2026-10-26), compilado sin pruebas; ejemplos calculados con las clases compiladas, pantallas sin recorrer.** La llegada se estima desde la creación: plazos del flujo y, donde el plazo sigue pendiente, duraciones de referencia de V25 (`definicion_etapa.estimacion_*`: 31 y 45 días corridos de la calculadora en A5/B6 y A7/B8 de Ecuador; 24 h de B2, sin confirmar). No son plazos ni generan alertas. Planificación original guardada al crear (`planificacion_original`, solo inserción; los pedidos anteriores se reconstruyen al consultar y se marcan así); una etapa abierta después de lo estimado se proyecta hasta ahora. OpenAPI 0.25.0-borrador. Detalle, ejemplos y prompt: `documentos/entrega-cronograma-adr30-parte-a.md`.
- **Avisos y correos de etapa ADR-0032, parte A (2026-10-27), compilado sin pruebas, sin envíos reales ni recorrido.** La admin recibe cada transición y quien recibe el trabajo, el suyo (asignado, o rol y país menos quien actuó), en Mi bandeja, campana y correo. `notificaciones`: `RegistrarAvisosDeEtapaCasoDeUso` (oyente síncrono) escribe `aviso_etapa` (V27) y filas `AVISO_ETAPA` en el outbox; `GET /avisos` y `POST /avisos/leidos` pasan a `notificaciones`; `pedidos` aporta `EtapasParaNotificacionesAdaptador` y `usuarios` `ConsultarContactos`. Ya no se crean filas `TRANSICION`. Gmail solo envía filas creadas desde `NOTIFICACIONES_ENVIAR_DESDE` (vacío: nada). OpenAPI 0.27.0-borrador.
- **Recuperación y cambio de contraseña ADR-0033, parte A (2026-10-27), compilado sin pruebas ni envíos reales.** `POST /auth/recuperacion` (respuesta genérica), `/auth/recuperacion/restablecer` y `/auth/contrasena`; V28 `recuperacion_contrasena` (solo hash del token, creado al enviar) y `usuario.credenciales_cambiadas_en` (los JWT anteriores responden 401). Correo por Gmail con trabajador propio, apagado salvo `RECUPERACION_ENVIO_AUTOMATICO=true`; enlace con `RECUPERACION_URL_BASE`. Login con el logo del cliente y mostrar/ocultar contraseña. OpenAPI 0.28.0-borrador.
- **Documentos solo en Drive ADR-0034 (aclaración aprobada el 2026-10-31), parte A compilada y verificada en local contra Drive real, sin pruebas automáticas nuevas ni despliegue.** `ARCHIVOS_DESTINO=drive`: cada fragmento de la carga reanudable va a una sesión reanudable de Drive (`CargaADriveCasoDeUso`; V31 guarda solo ID reservado, carpeta y sesión cifrada); el adjunto se registra `COPIADO` y sin `clave_local` solo cuando Drive confirmó el archivo íntegro (SHA-256 por fragmento y total, validación técnica). Errores de Google: 503 `GOOGLE_NO_DISPONIBLE` explicado, reintento sin duplicados. Tokens OAuth cifrados en PostgreSQL (V29, `GOOGLE_OAUTH_ALMACEN=base`), callback HTTPS con salida de un solo uso, botón «Conectar Google Drive» en Usuarios. Supabase Storage retirado (la tabla de V30 se eliminó en V45, 2026-11-29; producción en Contabo, sin Render, Supabase ni Vercel). `local` (por defecto) conserva la fase 3.
- **Flujo A de Ecuador v2 ADR-0035 (2026-11-03), solo en local, sin commit ni despliegue.** V32 (esquema) y V33 (versión 2: 12 etapas, dos fases, A7 Aprobación de embarque, Aduana en A8). Módulo `embarques`: BL con Packing List versionado, foto de cada envío y decisiones de solo inserción. `A7` ya no identifica una etapa sin su versión: `PedidoResumen.versionFlujo`. V34 (2026-11-14): importadora por BL, checklist oficial de Aduana, alerta `PLAN_VENCIDO` y cola de WhatsApp (simulada salvo `WHATSAPP_MODO=cloud`). Checklist: un documento por ítem, ✓ automático al confirmarse el archivo (V35 `checklist_marca` sin uso). Token de acceso de 15 minutos. Reglas provisionales pendientes del cliente en ADR-0035. Las pruebas de integración siguen sin ejecutarse contra la v2. Plan: `.claude/PRPs/plans/a6-gestion-embarques-bl.plan.md`.
- *(Antecedente)* **Avisos de etapa ADR-0031, parte A (2026-10-26), compilado sin pruebas; consulta comprobada en la base restaurada, pantalla sin recorrer.** `GET /avisos` y `POST /avisos/leidos` (`pedidos`, `AvisosDeEtapaSql`): un pedido llegó o volvió a una etapa cuyo rol es distinto del de la etapa de origen; lo ve quien tiene hoy ese rol y el país, nunca quien actuó. V26 `aviso_lectura`. La campana suma los avisos no leídos y las alertas. Sin correo. OpenAPI 0.26.0-borrador.
- **Archivos ADR-0027, parte A (2026-10-26), compilado sin pruebas ni recorrido real.** Copias nuevas en `DECOKASA/{pedido}/{usuario-id8}/{AAAA-MM-DD}`; V24 `carpeta_pedido_drive` (intención al crear el pedido; cierra como OBSOLETA las intenciones globales por usuario pendientes); `GET`/`POST /pedidos/{id}/carpeta-drive` (admin con el país del pedido); país obligatorio en el formulario de usuario. Las copias anteriores no se mueven. Detalle: `documentos/entrega-archivos-adr27-parte-a.md`.
- **Fase 7, paso 7.5 de la parte A (2026-10-22), sin pruebas, builds ni llamadas; sin verificar.** V21 (configuración, tarifas, presupuesto, contadores y reservas), reserva atómica de los límites de F7-D2, count_tokens del contexto, tarifa de `claude-haiku-5-5` sembrada desde la documentación oficial **sin validar**, rutas de preguntar, consumo, tarifas y configuración, y chat por pedido (`/pedidos/:pedidoId/asistente`). Sin tarifa validada, con el interruptor de la base apagado o con `IA_HABILITADA=false` (el valor actual), preguntar responde 503 sin llamar al proveedor. Detalle: plan de la fase 7, "Resultado del paso 7.5".
- El repositorio de GitHub es público (comprobado el 2026-10-12) y ya contiene correos y teléfonos del demo y los logos del cliente (auditoría S5). ⏸ Pasarlo a privado lo decide el cliente. Mientras tanto, no subir secretos ni más datos del cliente.

## Comandos

Frontend (desde `frontend/`):

```bash
npm install
npm run dev       # Vite en http://localhost:3000 (escucha en 0.0.0.0); /api se envía a http://localhost:8080
npm run build     # build de producción en frontend/dist
npm run preview   # sirve el build
npm run lint      # chequeo de tipos: tsc --noEmit en modo strict (no hay ESLint)
npm run test      # Vitest (una pasada); npm run test:watch para modo observación
npm run coverage  # cobertura con @vitest/coverage-v8
npm run clean     # borra dist/ (funciona en PowerShell y en Bash)
```

Componentes de shadcn/ui: `npx shadcn add <componente>` (base `radix`). Revisar cada componente generado contra `DESIGN.md`: foco con `ring-ring` sin transparencia y altura mínima de 40 px (lo comprueban `src/components/ui/*.test.*`).

Backend (desde `backend/`; en PowerShell usar `.\gradlew.bat`):

```bash
./gradlew test       # pruebas; AplicacionArrancaIT usa Testcontainers y necesita Docker encendido
./gradlew check      # pruebas + ArchUnit + cobertura JaCoCo >= 80 % (informe en build/reports/jacoco)
./gradlew bootJar    # jar ejecutable en build/libs
```

La conexión a la base sale de `DB_URL`, `DB_USUARIO` y `DB_CONTRASENA`; no hay secretos en `application.yml`.

Docker (desde la raíz; copiar `.env.example` como `.env` y completar `POSTGRES_PASSWORD`, si falta no arranca):

```bash
docker compose up -d --build --wait   # PostgreSQL :5432 y backend :8080 (solo 127.0.0.1), frontend http://localhost:3000
docker compose up -d postgres         # solo la base, para trabajar con npm run dev y ./gradlew bootRun
docker compose ps                     # los tres deben estar "healthy"
docker compose logs -f backend
docker compose down                   # agrega -v para borrar también los datos de la base
```

El frontend de Docker y `npm run dev` usan el puerto 3000: no correr los dos a la vez.

## Frontend (frontend/src)

Acceso real desde el paso 1.8:

- `main.tsx` monta TanStack Query, `SesionProvider` y React Router.
- `rutas.tsx` declara las rutas y `App.tsx` es el layout (`Header`, `Sidebar` y `Outlet`).
- `api/` contiene el cliente, los esquemas Zod y las consultas.
- `auth/` contiene la sesión, el coordinador A3 y las rutas protegidas.

Pedidos (paso 2.5, sin verificar): rutas `/bandeja`, `/pedidos`, `/pedidos/nuevo` (admin) y `/pedidos/:pedidoId`; datos en `api/pedidos.ts` y pantallas en `components/pedidos/`. Las pantallas de pedidos del demo (`OrdersListView`, `OrderDetail`, `StagePanel`…) se retiraron. Resultado y pendientes: plan de la fase 2, "Resultado del paso 2.5".

El código restante del demo (`utils/orderState.ts`, `data/initialData.ts`, `utils/permissions.ts`, `utils/dateUtils.ts`, `types.ts` y las vistas sin ruta `DashboardView`, `AuditTrailView`, `OrderProductsTab`, `WarehouseCatalogView` y `Toast`) se eliminó el 2026-10-27 en la limpieza previa al despliegue: no tenía uso ni dependencias. Sus reglas ya están en el backend (`arquitectura.md` §9) o fuera de alcance (pausar/cancelar, checklist, producto por producto; `auditoria-demo.md`). Se puede consultar en el historial de Git (último commit que lo contiene: `059c6f9`).

- Alias `@/` apunta a `frontend/src/` (vite.config.ts y tsconfig.json; cambiado en el paso 1.2, antes no lo usaba ningún archivo).

## Reglas del proyecto

- Stack fijo. Frontend: React 19 + Vite + TypeScript + Tailwind 4 + shadcn/ui + TanStack Query + React Router + React Hook Form + Zod. Backend: Spring Boot 4.1 (ADR-0016; la rama 3 quedó sin soporte gratuito el 2026-06-30) + Java 21 + Gradle + Spring Security (JWT + BCrypt) + Spring Data JPA + Flyway + PostgreSQL + Docker. No cambiarlo sin un ADR.
- Arquitectura hexagonal en el backend: el dominio (pedidos, flujos, transiciones, plazos) no depende de Spring, JPA ni Google. Drive y Gmail son adaptadores.
- TDD: escribir las pruebas antes del código.
- Ramas: cada fase en `fase-N-nombre`, creada desde `develop`, con PR hacia `develop`. Nunca hacer commit directo en `main` ni en `develop`; `main` solo recibe `develop` al entregar una versión. Al pasar `develop` a `main`, confirmar con `git diff --stat develop main` que no quedan diferencias.
- Plazos en días hábiles con hora de Ecuador (UTC−5). Una fecha que cae en fin de semana pasa al lunes, y un retraso arrastra todas las etapas siguientes.
- Los permisos se validan en el servidor, nunca solo en la pantalla. El navegador nunca llama a Google: Drive y Gmail solo desde el backend.
- Código, comentarios y documentación en español, salvo los nombres técnicos donde la convención es inglés.
