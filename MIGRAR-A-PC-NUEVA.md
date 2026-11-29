# Tarea para Claude Code: dejar esta PC lista para trabajar DECOKASA y publicar en producción

Eres Claude Code en una PC nueva con Windows. Antes trabajaba en otra PC, y ahora todo se hace desde esta. Producción ya corre en un servidor VPS de Contabo con Docker Compose y no depende de ninguna PC. Responde siempre en español.

## Reglas

- **No toques producción sin mi confirmación explícita en cada paso que cambie algo.** Leer está permitido; reiniciar, actualizar o editar no lo está sin confirmación.
- Antes de cualquier actualización del servidor, respalda la base (`pg_dump`).
- No subas a GitHub ningún secreto: `.env`, `*.local.json`, `.decokasa`, IP ni contraseñas. El repositorio es público.
- No pidas que te escriba la contraseña en el chat. Cuando haga falta, dime que la escriba yo con `! <comando>`.
- Si algo falla, detente y explícame la causa antes de seguir.

## Paso 1: herramientas

Comprueba que estén instaladas e indícame cómo instalar las que falten:

- Git
- GitHub CLI (`gh`), ya autenticado
- Docker Desktop, encendido
- JDK 21 (Temurin): `JAVA_HOME` debe apuntar al 21
- Node.js LTS
- VS Code
- cliente OpenSSH (`ssh -V`)

## Paso 2: proyecto

```powershell
cd $env:USERPROFILE\Desktop
git clone https://github.com/ravivanco/decokasa-flow-products.git decoWeb
cd decoWeb
git checkout fase-7-colombia-ia
```

Lee `CLAUDE.md` y `GUIA-INSTALACION.md`. A partir de ahí, sigue la guía.

## Paso 3: archivos privados (los traigo en un USB)

Pregúntame en qué ruta están y cópialos:

- `.env` va a la raíz del proyecto.
- La carpeta `.decokasa` va a `C:\Users\<usuario>\.decokasa\`.
- `backend\semilla\*.local.json`, si lo traigo, va a `backend\semilla\`.

Comprueba que Git los ignora: `git status` no debe mostrarlos.

## Paso 4: levantar en local

Con la guía (`GUIA-INSTALACION.md`), levanta el sistema con Docker:

```powershell
docker compose up -d --build --wait
```

Verifica que los tres contenedores estén `healthy` y que el login funcione en http://localhost:3000.

## Paso 5: acceso al servidor con llave SSH

1. Pídeme la IP del servidor; está en el panel de Contabo.
2. Crea una llave:
   ```powershell
   ssh-keygen -t ed25519
   ```
3. Cópiala al servidor. La contraseña de root la escribo yo:
   ```
   ! type $env:USERPROFILE\.ssh\id_ed25519.pub | ssh root@<IP> "cat >> ~/.ssh/authorized_keys"
   ```
4. Crea el alias en `~/.ssh/config`:
   ```
   Host decokasa
     HostName <IP>
     User root
     IdentityFile ~/.ssh/id_ed25519
   ```
5. Comprueba que `ssh decokasa "docker compose ls"` entra sin pedir contraseña.

## Paso 6: revisar producción, solo lectura

Por SSH, sin cambiar nada:

- `docker compose ps`: estado de los contenedores. Primero busca en qué carpeta del servidor está el proyecto.
- `cat actualizar.sh`: qué hace y **qué rama descarga**.
- `git -C <carpeta> log --oneline -1` y `git branch`: qué versión está publicada.
- `docker compose logs --tail 50 backend`: debe terminar en `Started`, sin errores.
- La lista de **nombres** de variables del `.env` del servidor, sin sus valores: `cut -d= -f1 .env`. Compárala con `.env.example` y dime cuáles faltan.

Entrégame un resumen con la rama que publica el servidor, la versión publicada y si `fase-7-colombia-ia` ya está publicada o falta hacer el merge.

## Paso 7: dejar documentado

Agrega a `GUIA-INSTALACION.md`, §8, lo que encontraste: carpeta del proyecto en el servidor, rama que publica `actualizar.sh`, alias `ssh decokasa` y pasos exactos para publicar. **No pongas la IP ni secretos.** Muéstrame el cambio antes de hacer commit.

## Para publicar una versión (solo cuando yo lo pida)

1. Push y PR hacia la rama que publica el servidor. Haz el merge solo con mi confirmación.
2. Respaldo en el servidor:
   ```bash
   ssh decokasa
   docker compose exec postgres pg_dump -U <usuario> -Fc <base> > respaldo-$(date +%F).dump
   ```
3. Actualiza con `./actualizar.sh`.
4. Revisa con `docker compose logs -f backend`: debe aparecer la versión del esquema esperada y `Started`.
5. Prueba el login en la web de producción.
