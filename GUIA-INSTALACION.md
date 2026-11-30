# Guía de instalación y despliegue de DECOKASA

Guía para dejar el proyecto completo en una PC nueva (Windows), con Docker o con PostgreSQL local, y para desplegarlo. Al final está el historial de lo hecho.

> **Seguridad.** Este repositorio es público. Esta guía no tiene contraseñas, claves, tokens, correos ni direcciones de servidores. Esos datos viajan **solo por USB o almacenamiento privado**, nunca por GitHub, chat ni correo.

---

## 1. Qué es el proyecto

Web interna para seguir cada pedido de importación por etapas (Ecuador ↔ China), con responsable, plazo, documentos en Google Drive, avisos y asistente de IA.

| Parte | Tecnología |
|---|---|
| Frontend | React 19, Vite, TypeScript, Tailwind 4, shadcn/ui, TanStack Query, React Router, React Hook Form, Zod |
| Backend | Spring Boot 4.1, **Java 21**, Gradle 9.7 (wrapper), Spring Security (JWT + BCrypt), JPA, Flyway |
| Base de datos | PostgreSQL (17 en Docker, 18 en la instalación local) |
| Integraciones | Google Drive y Gmail (OAuth, solo desde el backend), OpenAI (asistente y resumen de embarque) |
| Contenedores | Docker Compose: `postgres`, `backend`, `frontend` (nginx) |

Flujos: **A** (pedido de Ecuador, versión 2 con 12 etapas y gestión de embarques por BL) y **B** (pedido propuesto por China).

---

## 2. Programas a instalar

| Programa | Versión | Notas |
|---|---|---|
| Git | última | |
| JDK | **21** (Eclipse Temurin) | Ver §9.1: `JAVA_HOME` debe apuntar al 21 |
| Node.js | 22 | Trae `npm` |
| Docker Desktop | última | Para la opción A y para las pruebas de integración (Testcontainers) |
| PostgreSQL | 18 | Solo para la opción B; puerto **5433** |
| VS Code o IntelliJ | última | Extensiones: §10 |

Comprobar:

```powershell
git --version
java -version          # debe decir 21
node -v                # v22.x
docker --version
```

---

## 3. Descargar el código

```powershell
cd $env:USERPROFILE\Desktop
git clone <URL-del-repositorio> decoWeb
cd decoWeb
git checkout fase-7-colombia-ia     # rama de trabajo actual
```

Ramas: cada fase en `fase-N-nombre`, PR hacia `develop`, y `develop` hacia `main` al entregar. Nunca commit directo en `main` ni en `develop`.

---

## 4. Archivos privados (no están en Git)

Copiarlos por USB desde la PC anterior:

| Qué | Dónde va | Para qué |
|---|---|---|
| Carpeta `.decokasa` | `C:\Users\<usuario>\.decokasa` | Script de arranque local, secreto JWT, clave de OpenAI, credenciales de Google, archivos locales, configuración de la base |
| Carpeta `documentos` | `decoWeb\documentos` | Requisitos, ADR, manuales, planes, ejemplos (está en `.gitignore`) |
| `backend/semilla/usuarios.local.json` | `decoWeb\backend\semilla\` | Usuarios iniciales (formato en `usuarios.ejemplo.json`) |
| `.env` de la raíz | `decoWeb\.env` | Variables de Docker (si se usa la opción A) |
| Respaldo de la base (`.dump`) | cualquier carpeta | Para restaurar los datos (§6) |

> Si el usuario de Windows de la PC nueva **no se llama igual**, cambiar las rutas `C:\Users\...` dentro de `.decokasa\local-restaurada\arrancar-backend.ps1` y `application-local.properties`.

---

## 5. Instalar y arrancar

### Opción A — Todo con Docker (lo más simple)

1. Copiar `.env.example` como `.env` y completar al menos `POSTGRES_PASSWORD` y `JWT_SECRETO` (sin ellos no arranca). El resto de variables está explicado en el mismo archivo.
2. Levantar:

```powershell
docker compose up -d --build --wait
docker compose ps            # los tres "healthy"
```

| Servicio | Dirección |
|---|---|
| Frontend | http://localhost:3000 |
| Backend | http://127.0.0.1:8080 (solo local) |
| PostgreSQL | 127.0.0.1:5432 |

Otros comandos:

```powershell
docker compose logs -f backend
docker compose down             # agrega -v para borrar también la base
docker compose up -d postgres   # solo la base
```

### Opción B — Desarrollo local (como en la PC anterior)

1. Instalar PostgreSQL 18 en el puerto **5433** y anotar la contraseña de `postgres`.
2. Restaurar la base (§6).
3. Revisar que `.decokasa\local-restaurada\postgres.env` tenga la contraseña de esta PC.
4. **Ventana 1, backend** (aplica las migraciones de Flyway al arrancar):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\.decokasa\local-restaurada\arrancar-backend.ps1"
# detener:
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\.decokasa\local-restaurada\arrancar-backend.ps1" -Modo Detener
```

También se puede arrancar desde el IDE; en ese caso detener antes el del script (los dos usan el puerto 8080).

5. **Ventana 2, frontend:**

```powershell
cd $env:USERPROFILE\Desktop\decoWeb\frontend
npm install
npm run dev        # http://localhost:3000, envía /api a http://localhost:8080
```

No correr a la vez el frontend de Docker y `npm run dev`: los dos usan el puerto 3000.

---

## 6. Base de datos: respaldar y restaurar

**Respaldar** (PC anterior):

```powershell
& "C:\Program Files\PostgreSQL\18\bin\pg_dump.exe" -h localhost -p 5433 -U postgres -Fc -f "$env:USERPROFILE\Desktop\decokasa.dump" <nombre-de-la-base>
```

**Restaurar** (PC nueva):

```powershell
$pg = "C:\Program Files\PostgreSQL\18\bin"
& "$pg\createdb.exe"   -h localhost -p 5433 -U postgres <nombre-de-la-base>
& "$pg\pg_restore.exe" -h localhost -p 5433 -U postgres -d <nombre-de-la-base> "RUTA\decokasa.dump"
```

El nombre de la base está en la configuración privada de `.decokasa`. Las migraciones están en `backend/src/main/resources/db/migration` (V1 a V41); Flyway aplica las que falten al arrancar. **Nunca editar una migración ya aplicada**: se corrige con otra nueva.

---

## 7. Integraciones (se configuran una vez)

### Google Drive y Gmail
- Entrar como admin → **Usuarios → Conectar Google Drive** y completar la pantalla de Google en menos de un minuto.
- Mientras la app de Google esté **"En pruebas"**, la autorización caduca a los **7 días** y hay que volver a conectar. Al publicarla, ya no caduca.
- El navegador nunca llama a Google: todo pasa por el backend.
- Si no conecta, el log muestra `google.oauth no se completó la autorización tipo=… causa=…`; la causa indica el error exacto (red, certificado, etc.).

### Asistente de IA (OpenAI)
- La clave de OpenAI va en el archivo privado de `.decokasa` (local) o en la variable `DECOKASA_OPENAI_API_KEY` (servidor). **Nunca en el chat ni en Git.**
- Modelo: `gpt-5-mini`. En **Configuración → Asistente IA** (solo admin): validar la tarifa una vez y activar. Volver a activar solo si se acabó el saldo.
- Resumen de embarque (ADR-0037): la IA lee la Orden de Pedido una sola vez al crearse y, al enviar los BL, muestra a Admin y a Compras qué pedidos llegan en cada BL, los anteriores y el desglose de cantidades.

### Gmail y WhatsApp
- Los correos automáticos están apagados salvo que se active en la configuración. WhatsApp está simulado (pendiente del cliente).

---

## 8. Despliegue a producción

### Dónde corre

Todo está en un **servidor VPS de Contabo** con Docker Compose (comprobado el 2026-11-29). Render, Supabase y Vercel, usados en octubre de 2026, quedaron retirados: el código ya no tiene su configuración y la tabla de Supabase se eliminó en V45.

| Qué | Dónde |
|---|---|
| Carpeta del proyecto | `/opt/decoweb` (clon de GitHub en la rama `main`) |
| Contenedores | `decokasa-postgres`, `decokasa-backend`, `decokasa-frontend` (todos solo en `127.0.0.1`) |
| HTTPS | **Caddy** en el servidor (`/etc/caddy/Caddyfile`), que reenvía el dominio a `127.0.0.1:3000`; el certificado es automático |
| Secretos | `/opt/decoweb/.env` (no está en GitHub). `docker-compose.override.yml` hace que el backend reciba todas sus variables |
| Cambio local del servidor | `docker-compose.yml` publica el frontend en `127.0.0.1:3000` (no en `3000`), para que solo entre por Caddy. Por eso se actualiza con `--autostash` |
| Respaldos | `/root/respaldo-*.dump`, hechos a mano antes de cada publicación (todavía no hay respaldo automático ni copia fuera del servidor) |

### Acceso por SSH

Cada PC tiene su propia llave. Una vez por PC:

```powershell
ssh-keygen -t ed25519 -N '""'      # sin frase
type $env:USERPROFILE\.ssh\id_ed25519.pub | ssh root@<IP> "mkdir -p ~/.ssh && cat >> ~/.ssh/authorized_keys"
```

y en `~/.ssh/config`:

```
Host decokasa
  HostName <IP>
  User root
  IdentityFile ~/.ssh/id_ed25519
```

Desde ahí basta con `ssh decokasa`. La IP está en el panel de Contabo; no se escribe en el repositorio.

### Pasos para publicar una versión

No existe `actualizar.sh`: se publica con estos pasos.

1. En la PC: commit y push de una rama; PR hacia `develop` y, después, de `develop` hacia `main`.
2. En el servidor, **antes de nada, respaldar la base**:
   ```bash
   ssh decokasa
   cd /opt/decoweb
   docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB"' > /root/respaldo-$(date +%F-%H%M).dump
   ls -lh /root/respaldo-*.dump | tail -1     # debe pesar más de 0
   ```
3. Si la versión trae variables nuevas, agregarlas al `.env` sin que queden en el historial (`read -s`).
4. Bajar el código y reconstruir:
   ```bash
   git fetch origin && git pull --autostash origin main
   DECOKASA_VERSION=$(git rev-parse --short HEAD) docker compose up -d --build --wait
   ```
5. Revisar: `docker compose ps` (los tres `healthy`), `docker compose logs --tail 80 backend` (migraciones sin error y `Started`) y `https://<dominio>/api/v1/salud`, que muestra el commit publicado.
6. En la web, **Ctrl + F5**. Si la versión trae IA, validar la tarifa y activar (§7).

### Vista previa para el cliente sin desplegar (túnel temporal)
```powershell
# Ventana 1
cd frontend
$env:__VITE_ADDITIONAL_SERVER_ALLOWED_HOSTS = ".trycloudflare.com"
npx vite --port=3001 --strictPort --host=127.0.0.1
# Ventana 2
& "C:\Program Files (x86)\cloudflared\cloudflared.exe" tunnel --no-autoupdate --url http://127.0.0.1:3001
# Ventana 3: reiniciar el backend permitiendo el enlace del túnel
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\.decokasa\local-restaurada\arrancar-backend.ps1" -OrigenExtra "https://<enlace>.trycloudflare.com"
```
El enlace cambia cada vez y deja de funcionar al cerrar las ventanas.

---

## 9. Problemas conocidos y solución

### 9.1 Gradle o el IDE arrancan con otra versión de Java
Causa: `JAVA_HOME` de usuario apunta a JDK 17 (o 26). Solución:
```powershell
[Environment]::SetEnvironmentVariable('JAVA_HOME','C:\Program Files\Eclipse Adoptium\jdk-21.<versión>-hotspot','User')
```
Cerrar y abrir terminales e IDE. Comprobar con `.\gradlew.bat --version` (debe decir 21).

### 9.2 "Puerto 8080 ocupado"
Hay otro backend corriendo (IDE o script). Detener uno de los dos.

### 9.3 Las pruebas de integración fallan con "Could not find a valid Docker environment"
Encender Docker Desktop: las pruebas `*IT` usan Testcontainers.

### 9.4 Login por el túnel responde 403
El backend no tiene el enlace del túnel en CORS: reiniciarlo con `-OrigenExtra`.

### 9.5 Copias a Drive con `terminal=true`
Fallaron porque Drive no estaba conectado. Conectar Drive y volver a programarlas.

---

## 10. Extensiones de VS Code (solo CLI)

PC anterior:
```powershell
code --list-extensions > extensiones-vscode.txt
```
PC nueva:
```powershell
Get-Content .\extensiones-vscode.txt | ForEach-Object { code --install-extension $_ --force }
```
Configuración y atajos: copiar `%APPDATA%\Code\User\settings.json` y `keybindings.json`.

---

## 11. Comandos del día a día

Frontend (`frontend/`):
```bash
npm run dev       # desarrollo
npm run build     # build de producción
npm run lint      # tipos (tsc strict)
npm run test      # Vitest
```

Backend (`backend/`, en PowerShell `.\gradlew.bat`):
```bash
./gradlew test       # pruebas (las IT necesitan Docker)
./gradlew check      # pruebas + ArchUnit + cobertura >= 80 %
./gradlew bootJar    # jar ejecutable
```

---

## 12. Historial de lo hecho

| Fase / ADR | Qué se hizo |
|---|---|
| Fase 0 | Documentación: requisitos, arquitectura hexagonal (R1–R9), contrato OpenAPI, modelo de datos, diseño |
| Fase 1 | Acceso: login (correo, usuario o teléfono), JWT de 15 min y renovación con cookie, bloqueo tras 5 fallos, gestión de usuarios y roles, revisión de seguridad (A1, A2, A4, M2, N1) |
| Fase 2 | Pedidos, bandeja, acciones por etapa, archivos, observaciones, reasignación e historial |
| Fase 3 | Archivos locales y copia a Google Drive |
| Fase 6 | Flujo B (pedido propuesto por China) |
| Fase 7 | Asistente IA por pedido, presupuesto y controles de consumo |
| ADR-0027/0028 | Carpetas de Drive por pedido, autor y día; documentos servidos desde DECOKASA |
| ADR-0029/0030 | Inicio con estadísticas y alertas; cronograma con llegada estimada |
| ADR-0032/0033 | Avisos y correos de etapa; recuperación y cambio de contraseña |
| ADR-0034 | Documentos solo en Google Drive (carga reanudable, tokens cifrados en la base) |
| ADR-0035 | Flujo A v2: gestión de embarques por BL, Packing List versionado, importadora por BL, checklist de Aduana, alerta de plan vencido |
| Flujo B v2 | Documentos confidenciales, restablecimiento de contraseña por Admin |
| ADR-0036 | Asistente con OpenAI (`gpt-5-mini`), página de configuración del asistente |
| ADR-0037 | Resumen de embarque con IA: lectura de la Orden de Pedido (Excel/CSV) y desglose por BL |

### Pendientes conocidos
- Ejecutar las pruebas de integración contra la versión 2 de los flujos (necesitan Docker).
- Integración continua (CI) y respaldos automáticos en el servidor.
- Publicar la app de Google OAuth (evita reconectar cada 7 días).
- Comparar el Packing List en el resumen de embarque y enviarlo por correo a Admin.
- Límite de peticiones por IP (M1).
- Decidir si el repositorio pasa a privado (lo decide el cliente).
