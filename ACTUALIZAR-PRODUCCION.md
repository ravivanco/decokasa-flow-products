# Tarea para Claude Code: publicar en producción (servidor Contabo) la última versión de `main`

Ya subí mis cambios a GitHub, pero no se ven en la web de producción. Tu tarea es dejar el servidor con la última versión de `main`. Producción corre en un VPS de Contabo con Docker Compose; el script `actualizar.sh` del servidor descarga el código de GitHub, lo reconstruye y reinicia los contenedores. Responde en español.

## Reglas

- **Pídeme confirmación antes de cada comando que cambie algo en el servidor**: respaldo, `actualizar.sh`, `docker compose up` o editar archivos. Los comandos de solo lectura no la necesitan.
- **Respalda la base antes de actualizar, siempre.**
- No me pidas la contraseña en el chat. Para comandos que la pidan, dime que los ejecute yo con `! <comando>`.
- No muestres valores del `.env` del servidor; como mucho, los nombres de las variables.
- No pongas la IP ni secretos en archivos del repositorio.
- Si algo falla, detente y explícame la causa antes de seguir.

## Paso 0: acceso

1. Pídeme la IP del servidor; está en el panel de Contabo.
2. Si ya existe `~/.ssh/id_ed25519` y el alias `decokasa` en `~/.ssh/config`, usa `ssh decokasa`.
3. Si no existen, créalos así para no depender de la contraseña:
   - Crea la llave con `ssh-keygen -t ed25519`, sin frase o con la que yo elija.
   - Dime que copie la llave con:
     ```
     ! type $env:USERPROFILE\.ssh\id_ed25519.pub | ssh root@<IP> "mkdir -p ~/.ssh && cat >> ~/.ssh/authorized_keys"
     ```
   - Agrega a `~/.ssh/config`:
     ```
     Host decokasa
       HostName <IP>
       User root
       IdentityFile ~/.ssh/id_ed25519
     ```
   - Comprueba con `ssh decokasa "echo ok"`.

## Paso 1: diagnóstico, solo lectura

1. En la PC: `git fetch --all` y anota el último commit de `origin/main` (`git log --oneline -1 origin/main`).
2. En el servidor, encuentra la carpeta del proyecto: la que tiene `docker-compose.yml` y `actualizar.sh`.
3. En esa carpeta:
   - `cat actualizar.sh`: qué rama descarga y qué comandos ejecuta.
   - `git status -sb` y `git log --oneline -1`: qué commit está publicado y si hay cambios locales en el servidor.
   - `docker compose ps`: estado de los contenedores.
   - `docker compose logs --tail 50 backend`: errores y versión del esquema.
   - `cut -d= -f1 .env`: solo los nombres. Compáralos con `.env.example` del repositorio y dime cuáles faltan.
4. Dame un resumen:
   - el commit publicado frente al de `origin/main`;
   - la rama que descarga el script;
   - las variables que faltan;
   - la causa probable de que no se vean los cambios.

Causas posibles:
- el script no se ejecutó;
- el script descarga otra rama;
- hay cambios locales en el servidor que bloquean el `git pull`;
- el frontend no se reconstruyó;
- la caché del navegador.

## Paso 2: actualizar, con mi confirmación

1. Respaldo, con el usuario y la base de las variables del contenedor:
   ```bash
   docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB"' > respaldo-$(date +%F-%H%M).dump
   ls -lh respaldo-*.dump   # debe pesar más de 0
   ```
2. Si faltan variables nuevas en el `.env`, dime cuáles. Las escribo yo, sin que queden en el historial de la terminal (`read -s`).
3. Ejecuta `./actualizar.sh`.
4. Si el script no reconstruye el frontend o no descarga `main`, propónme el arreglo antes de aplicarlo. Por ejemplo: `git pull origin main` seguido de `docker compose up -d --build`.

## Paso 3: verificar

- `git log --oneline -1` en el servidor tiene que ser igual al commit de `origin/main`.
- `docker compose ps`: todos los contenedores en `healthy` o `running`.
- `docker compose logs --tail 80 backend`: Flyway aplicó las migraciones sin error y aparece `Started`.
- Pídeme que abra la web de producción con **Ctrl + F5** y que confirme que veo los cambios.

## Paso 4: documentar

Agrega a `GUIA-INSTALACION.md`, §8, sin la IP ni secretos:
- la carpeta del proyecto en el servidor;
- la rama que publica `actualizar.sh`;
- el alias `ssh decokasa`;
- cualquier arreglo que hayamos hecho.

Muéstrame el cambio antes de hacer commit.
