# P07 — Despliegue local, respaldo y recuperación

## Alcance y seguridad

Esta guía es para laboratorio local: Compose publica los puertos solo en `127.0.0.1`. HTTP Basic no cifra contraseñas; no exponga esta configuración a una red pública. Para HTTPS se requieren TLS y HSTS configurados conjuntamente, además de una solución de identidad apropiada. No coloque contraseñas en comandos, capturas, repositorio o logs. Los ejemplos de datos y usuarios deben ser ficticios.

Los resultados observados se indican en la tabla final. La configuración del proyecto original y la restauración sobre una base real no se han probado como parte de esta guía.

## 1. Revisión y requisitos

Obtenga el repositorio desde la ubicación institucional o remota autorizada, por ejemplo:

```bash
git clone <URL_DEL_REPOSITORIO> pr06
cd pr06
git status --short --branch
git log -5 --oneline
```

Sustituya los marcadores entre `<...>` y las rutas de ejemplo antes de ejecutar los comandos; no son valores literales.

Seleccione la rama P07 disponible localmente con `git switch pr06-p07-seguridad`, después de revisar y conservar cualquier cambio propio. Si la rama solo existe en otro repositorio, primero obténgala por el procedimiento autorizado; no se publica ni se descarga automáticamente con esta guía. Para reproducibilidad registre el commit `git rev-parse HEAD`. La evidencia de controles de este incremento corresponde al código presente desde `9d1aa0d9`; confirme que también se incluyen los archivos de guía deseados.

```bash
git rev-parse HEAD
docker --version
docker compose version
java -version
mvn -version
node --version
npm --version
```

Compose usa imágenes que incluyen Java 11, Maven 3.9.9, Node 18.20.8, Angular 16.2.12 y PostgreSQL 16. Para compilación individual utilice JDK 11, Maven, Node 18 y el navegador Chrome/Chromium compatible con Karma; para los verificadores se necesitan además Python 3, Node, un navegador y dependencias Angular instaladas con `npm ci`. El navegador se puede indicar con `CHROME_BIN`. Las versiones de herramientas en el host pueden diferir de las imágenes; registre las efectivamente utilizadas.

## 2. Variables de entorno

Desde la raíz, cree la plantilla solo si no existe. Si ya existe `.env`, revíselo localmente sin imprimirlo y consérvelo:

```bash
if [ ! -e .env ]; then (umask 077; cp -n .env.example .env); else printf '%s\n' '.env ya existe; no se sobrescribió'; fi
```

Compose exige `PR06_DOCKER_DB_PASSWORD`, `PR06_DOCKER_BASIC_USER` y `PR06_DOCKER_BASIC_PASSWORD`. `PR06_DOCKER_DB_NAME` y `PR06_DOCKER_DB_USER` tienen valores predeterminados. `PR06_DOCKER_CONSULTOR_USER` y `PR06_DOCKER_CONSULTOR_PASSWORD` son opcionales como pareja: defina ambos para habilitar CONSULTOR; su usuario debe ser distinto al de OPERADOR. Los puertos opcionales son `PR06_FRONTEND_PORT`, `PR06_BACKEND_PORT` y `PR06_DB_PORT`.

Para un volumen de prueba nuevo, una opción es definir nombres ficticios y capturar las contraseñas sin eco en la sesión, sin escribirlas en el historial:

```bash
export PR06_DOCKER_BASIC_USER=operador_local
export PR06_DOCKER_CONSULTOR_USER=consultor_local
read -r -s -p 'Contraseña local de PostgreSQL: ' PR06_DOCKER_DB_PASSWORD; printf '\n'
read -r -s -p 'Contraseña local de OPERADOR: ' PR06_DOCKER_BASIC_PASSWORD; printf '\n'
read -r -s -p 'Contraseña local de CONSULTOR: ' PR06_DOCKER_CONSULTOR_PASSWORD; printf '\n'
export PR06_DOCKER_DB_PASSWORD PR06_DOCKER_BASIC_PASSWORD PR06_DOCKER_CONSULTOR_PASSWORD
```

Use contraseñas de laboratorio distintas y no vacías. Las variables exportadas tienen prioridad sobre `.env`; no ejecute `source .env` ni muestre `docker compose config` completo. En una base existente use las credenciales ya válidas: cambiar variables de inicialización no cambia la contraseña almacenada en PostgreSQL. Para ejecución individual del backend se usan `DB_URL`, `DB_USER`, `DB_PASSWORD`, `API_BASIC_USER`, `API_BASIC_PASSWORD` y, opcionalmente como pareja, `API_CONSULTOR_USER` y `API_CONSULTOR_PASSWORD`.

## 3. Preparación de la base y arranque

Identifique previamente el proyecto, base, volumen y puertos. `compose.yaml` usa por defecto el proyecto `pr06-p05` y el volumen `pr06-p05_pr06_p05_postgres_data`; no presuponga que esté vacío. Los puertos predeterminados son 4200, 8080 y 5433, respectivamente. Revise disponibilidad sin imprimir configuraciones sensibles:

```bash
docker volume ls --filter label=com.docker.compose.project=pr06-p05
ss -ltn '( sport = :4200 or sport = :8080 or sport = :5433 )'
docker compose config --quiet
```

**Volumen vacío y nuevo:** al inicializarlo, PostgreSQL ejecuta en orden `schema.sql`, `data.sql` y `docs/P06/01-telemetria.sql` montados de solo lectura. Son datos de ejemplo; no use esta ruta para reinicializar una base existente.

**Base P05 existente:** PostgreSQL no vuelve a ejecutar los scripts de `/docker-entrypoint-initdb.d` en un volumen ya inicializado. Identifique la base y su versión, verifique la tabla `public.lectura_iot`, respalde y ensaye la restauración. Si falta, revise las claves referenciadas y ensaye exclusivamente el SQL P06 en una copia; solo con autorización para esa base aplíquelo una vez con `psql -X -1 -v ON_ERROR_STOP=1`. No vuelva a ejecutar `schema.sql` ni `data.sql`. `IF NOT EXISTS` no valida la definición de objetos existentes. La experiencia registrada para el proyecto se describe en [01-evidencia-esquema.md](01-evidencia-esquema.md).

Construya y arranque desde la raíz cuando el destino y las variables sean correctos:

```bash
docker compose build
docker compose up -d
docker compose ps
docker compose exec -T db sh -c 'pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
curl -sS -o /dev/null -w 'salud=%{http_code}\n' http://localhost:4200/api/health
curl -sS -o /dev/null -w 'SPA=%{http_code}\n' http://localhost:4200/
```

La primera ejecución integrada también puede hacerse con `docker compose up -d --build`. Espere el healthcheck de PostgreSQL y la respuesta HTTP del backend: `depends_on` para frontend solo comprueba que el backend haya arrancado, no que esté listo. Compruebe en navegador `http://localhost:4200`; introduzca credenciales, guárdelas en memoria y use Actualizar o Consultar en la vista. Al recargar el navegador las credenciales se pierden.

## 4. Autenticación, telemetría y pruebas

En una base de prueba aislada, la salud debe responder 200; sesiones sin credenciales, 401. El consultor puede leer sesiones, participantes, registros y telemetría; no puede escribir. `curl --user` con solo el nombre solicita la contraseña sin incluirla en el comando. Evite imprimir cuerpos con información de participantes:

```bash
curl -sS -o /dev/null -w 'sesiones anónimo=%{http_code}\n' http://localhost:4200/api/sesiones
curl -sS -o /dev/null -w 'sesiones consultor=%{http_code}\n' --user "$PR06_DOCKER_CONSULTOR_USER" http://localhost:4200/api/sesiones
curl -sS -o /dev/null -w 'telemetría consultor=%{http_code}\n' --user "$PR06_DOCKER_CONSULTOR_USER" 'http://localhost:4200/api/telemetria?sesionId=1'
curl -sS -o /dev/null -w 'escritura consultor=%{http_code}\n' --user "$PR06_DOCKER_CONSULTOR_USER" -H 'Content-Type: application/json' -d '{}' http://localhost:4200/api/registros
```

El último comando debe responder 403; ejecútelo solo en una base aislada, puesto que depende de la configuración correcta del rol. Para probar 201 y 400 sin afectar datos existentes utilice el verificador siguiente: crea un proyecto Compose y volumen propios, usa credenciales efímeras, prueba telemetría ficticia y retira sus recursos. Compruebe puertos libres, Docker, Node, navegador y `frontend-angular/node_modules` antes de iniciarlo. Sus artefactos se guardan temporalmente y se eliminan al terminar; no sobrescribe las evidencias históricas.

```bash
CHROME_BIN=/ruta/al/navegador python3 scripts/verify-p06-compose.py
```

Opcionalmente, `P06_FRONTEND_PORT`, `P06_BACKEND_PORT` y `P06_DB_PORT` permiten elegir otros puertos locales para ese verificador. Para ejecutar el simulador y la prueba de desconexión en otra base temporal:

```bash
JAVA_HOME=/ruta/al/jdk11 PATH=/ruta/al/jdk11/bin:$PATH mvn -f api-spring/pom.xml -DskipTests package
JAVA_HOME=/ruta/al/jdk11 CHROME_BIN=/ruta/al/navegador P06_DB_ENGINE=docker16 python3 scripts/verify-p06.py
```

Este segundo script utiliza los puertos 55439, 8080 y 4200; compruebe que estén libres **antes** de ejecutarlo. No lo ejecute si alguno pertenece a un servicio existente: el script no verifica la identidad de un servicio ya escuchando en esos puertos. Usa PostgreSQL temporal y ejecuta los SQL solo en esa base.

Pruebas unitarias y compilación:

```bash
JAVA_HOME=/ruta/al/jdk11 PATH=/ruta/al/jdk11/bin:$PATH mvn -f api-spring/pom.xml test
cd frontend-angular
npm ci
CHROME_BIN=/ruta/al/ejecutable-del-navegador npm test -- --no-watch --no-progress --browsers=ChromeHeadless
npm run build -- --configuration production
cd ..
```

Use el ejecutable real del navegador: en el ensayo final, un script envolvente de Brave dejó el proceso abierto tras mostrar 29 éxitos; el ejecutable real permitió que Karma terminara con código 0. No considere terminada una prueba que se cierre por timeout.

## 5. Respaldo lógico

Confirme el contenedor, la base y el volumen antes de copiar datos. Los respaldos pueden contener información sensible: guárdelos fuera del repositorio, con permisos restringidos y conforme a la política del equipo. El siguiente ejemplo crea un directorio nuevo en `/tmp`; tras verificarlo, consérvelo en un almacenamiento seguro y persistente. `/tmp` puede limpiarse al reiniciar.

```bash
umask 077
backup_dir=$(mktemp -d /tmp/pr06-respaldo.XXXXXXXX)
backup_file="$backup_dir/postgresql.dump"
(set -o noclobber; docker compose exec -T db sh -c 'exec pg_dump -Fc -U "$POSTGRES_USER" -d "$POSTGRES_DB"' > "$backup_file")
test -s "$backup_file"
stat -c '%s bytes' "$backup_file"
sha256sum "$backup_file"
docker compose exec -T db pg_restore --list < "$backup_file" > /dev/null
```

Deténgase si cualquier comando falla. El hash permite comprobar que el archivo no cambió; `--list` no demuestra que sus datos puedan restaurarse. No registre la salida de la lista si pudiera revelar metadatos sensibles.

## 6. Restauración de prueba y rollback

La restauración de prueba se realiza únicamente en un contenedor PostgreSQL temporal, sin red y con almacenamiento `tmpfs`. Su autenticación `trust` se limita a este ensayo aislado; nunca la use para un servicio accesible por red. Ejecute los pasos por separado, verificando cada resultado:

```bash
trial_id=$(docker run -d --rm --network none --tmpfs /var/lib/postgresql/data -e POSTGRES_HOST_AUTH_METHOD=trust -e POSTGRES_DB=pr06_restauracion postgres:16-alpine)
docker exec "$trial_id" pg_isready -U postgres -d pr06_restauracion
docker exec -i "$trial_id" pg_restore --exit-on-error --no-owner --no-privileges -U postgres -d pr06_restauracion < "$backup_file"
docker exec "$trial_id" psql -X -v ON_ERROR_STOP=1 -U postgres -d pr06_restauracion -At -c "SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'"
```

Si `pg_isready` aún no acepta conexiones, espere y repítalo; no continúe si falla. Para una base P06 sin escrituras concurrentes durante el respaldo y la comparación, compare recuentos agregados sin mostrar registros:

```bash
count_query="SELECT 'dispositivo',count(*) FROM dispositivo UNION ALL SELECT 'evento',count(*) FROM evento UNION ALL SELECT 'incidencia',count(*) FROM incidencia UNION ALL SELECT 'participante',count(*) FROM participante UNION ALL SELECT 'registro',count(*) FROM registro UNION ALL SELECT 'sesion',count(*) FROM sesion UNION ALL SELECT 'lectura_iot',count(*) FROM lectura_iot ORDER BY 1"
docker compose exec -T db sh -c 'exec psql -X -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At -c "$1"' sh "$count_query" > "$backup_dir/conteos-origen.txt"
docker exec "$trial_id" psql -X -v ON_ERROR_STOP=1 -U postgres -d pr06_restauracion -At -c "$count_query" > "$backup_dir/conteos-restauracion.txt"
diff -u "$backup_dir/conteos-origen.txt" "$backup_dir/conteos-restauracion.txt"
docker stop "$trial_id"
```

Los recuentos y metadatos por sí solos no prueban la integridad de todos los datos. Si hay escrituras concurrentes, los recuentos pueden corresponder a momentos distintos; coordine una ventana sin escrituras o una comparación con la misma instantánea. `docker stop` elimina solo el contenedor temporal creado con `--rm`; no use el identificador del servicio original. Si un paso falla, deténgase y revise el recurso temporal antes de retirarlo. La recuperación sobre una base existente requiere autorización y un plan independiente; no se ensayó aquí.

Para evaluar rollback de código, primero registre `git status --short --branch` y `git rev-parse HEAD`, revise y conserve cambios no confirmados y el respaldo. Pruebe una revisión anterior en un clon separado, sin alterar la rama de trabajo:

```bash
trial_dir=$(mktemp -d /tmp/pr06-codigo.XXXXXXXX)
git clone --no-local --no-hardlinks . "$trial_dir/repositorio"
git -C "$trial_dir/repositorio" switch --detach <COMMIT_ANTERIOR>
git -C "$trial_dir/repositorio" rev-parse HEAD
```

Para reconstruir la revisión seleccionada, hágalo desde ese clon con un nombre Compose, puertos y volumen **nuevos**, y una configuración de prueba separada; por ejemplo, `docker compose -p <PROYECTO_TEMPORAL> --env-file <ARCHIVO_TEMPORAL> up -d --build`. El nombre debe comenzar con letra o dígito y usar solamente minúsculas, dígitos, guiones o guiones bajos. Compruebe que el proyecto no exista antes de usarlo. Este rebuild posterior al rollback está **PENDIENTE** de ensayo. En el proyecto real, considere `git revert` de commits concretos o una revisión separada tras revisar el estado; no use `git reset --hard`. Un rollback del código no revierte automáticamente el esquema, datos ni credenciales, y una versión anterior podría no ser compatible con ellos.

Para detener servicios sin borrar el volumen:

```bash
docker compose stop
# Alternativa: docker compose down
```

Detener o retirar contenedores no equivale a borrar datos persistentes. No use `docker compose down -v` sobre el proyecto original ni elimine su volumen. Antes de retirar cualquier recurso temporal compruebe su nombre, proyecto y contenido.

## 7. Diagnóstico frecuente

| Síntoma | Comprobación y acción |
|---|---|
| Puerto ocupado | Identifique el proceso y cambie los puertos del proyecto temporal; no detenga servicios ajenos. |
| Compose exige variables | Configure las variables requeridas sin imprimirlas; el consultor exige ambos valores o ninguno. |
| Base existente rechaza conexión | Verifique destino y credenciales vigentes; cambiar las variables de inicialización no actualiza usuarios existentes. |
| `lectura_iot` ausente | Identifique y respalde la base; siga la ruta de actualización P06 descrita arriba. No reinicialice el volumen. |
| 401 o 403 | 401 indica credenciales ausentes o incorrectas; 403 indica falta de permiso. CONSULTOR no puede escribir. |
| Angular no muestra datos | Introduzca credenciales, pulse Actualizar/Consultar y compruebe `/api/health`. No recargue el navegador sin volver a introducirlas. |
| API 503 | Revise salud de PostgreSQL y conectividad sin mostrar credenciales; no reinicialice la base. |

## 8. Comprobaciones realizadas

Los recorridos siguientes se realizaron el 27 de noviembre de 2026 con bases y datos ficticios aislados; no son pruebas del despliegue original. El resumen se conserva en esta tabla y en [02-evidencia-controles.md](02-evidencia-controles.md); las capturas temporales no se conservan.

| ID | Operación | Esperado | Obtenido | Estado | Evidencia |
|---|---|---|---|---|---|
| D01 | `verify-p06-compose.py`: salud y lecturas | 200 autenticado; 401 anónimo | 200 y 401 | VERIFICADO | Salida del verificador en esta tarea; [controles](02-evidencia-controles.md). |
| D02 | Escrituras en Compose temporal | 201 operador; 400 inválido; 403 consultor | 201, 400 y 403; recuento de registros sin cambios ante 403 | VERIFICADO | Salida y aserciones del verificador. |
| D03 | SPA, CSP y PostgreSQL temporal | Lectura autenticada mostrada y persistida | Angular mostró la lectura; consulta SQL y API coincidieron; sin eventos CSP observados | VERIFICADO | Verificador de navegador y Compose. |
| D04 | `verify-p06.py` y simulador | Emisiones, historial y desconexión | Tres emisiones; historial con cinco filas y aviso de desconexión | VERIFICADO | Salida del recorrido aislado de esta tarea. |
| D05 | `pg_dump -Fc`, hash, `pg_restore --list` y restauración aislada | Archivo legible y recuentos coincidentes | Archivo no vacío, lista legible y recuentos coincidentes | VERIFICADO | Ensayo temporal de esta tarea; [esquema](01-evidencia-esquema.md) documenta el respaldo anterior. |
| D06 | Revisión anterior y retorno en clon temporal | Revisiones seleccionadas correctamente | Cambio y retorno correctos | VERIFICADO | Ensayo Git de esta tarea; rebuild posterior **PENDIENTE**. |
| D07 | Servicios originales con base existente | Lecturas disponibles sin modificar datos | No se inició frontend ni backend originales | PENDIENTE | No ejecutado: las variables actuales del operador no estaban disponibles de forma segura. |
| D08 | Rollback de código con reconstrucción y recuperación de datos reales | Recuperación integral | No ejecutado | PENDIENTE | Requiere plan y autorización separados. |
| D09 | Plantilla, `config --quiet`, respaldo mediante `compose exec`, parada y arranque | Sin sobrescribir la configuración; volumen temporal conservado | Plantilla creada, respaldo legible y tabla P06 conservada tras `stop`/`start` | VERIFICADO | Ensayo Compose temporal de esta tarea. |
| D10 | Regresión final con dependencias actualizadas | Backend y frontend aprobados; roles, cabeceras y SPA operativos | 50 backend y 29 frontend con salida 0; 200/201/400/401/403; ambos roles y telemetría visibles sin eventos CSP observados | VERIFICADO | Ensayo aislado posterior y [controles](02-evidencia-controles.md). |

Durante D09, el primer intento fue rechazado porque el nombre aleatorio del proyecto contenía mayúsculas; no llegó a iniciar servicios. Se convirtió el sufijo a minúsculas y el ensayo se repitió correctamente.
