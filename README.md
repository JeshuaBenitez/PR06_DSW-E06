# PR06 — Control de asistencia con eventos

Proyecto académico de Desarrollo de Sistemas Web para consultar sesiones y participantes, registrar asistencia manual de tipo `ENTRADA`, evitar duplicados y consultar los registros persistidos. P05 reutiliza las reglas funcionales de P02/P03, sin sustituir el legado.

**P06:** el simulador de aforo, la API de telemetría, el historial y el dashboard se describen en [el reporte P06](docs/P06/P06_EQUIPO_DSW-E06.md). El informe completo está en [DOCX](docs/P06/P06_EQUIPO_DSW-E06.docx).

El recorrido P06 con los tres servicios Docker Compose se reproduce con `python3 scripts/verify-p06-compose.py`; utiliza un proyecto, credenciales y artefactos temporales. No sobrescribe la evidencia histórica.

**P07:** consulte la [guía de despliegue local y recuperación](docs/P07/03-guia-despliegue.md) y las evidencias sanitizadas en `docs/P07/`.

## Evolución del proyecto

| Incremento | Tecnología | Alcance |
| --- | --- | --- |
| P02 | JSP, Servlets, JDBC y PostgreSQL | Implementación Web 1.0 original. Permanece en `pr06_p02/`. |
| P03 | JSF 2.3, PrimeFaces y PostgreSQL | Evolución de interfaz y evidencia histórica. |
| P05 | Angular 16, Spring Boot y PostgreSQL | API REST, SPA, HTTP Basic local, pruebas y Docker Compose. |
| P06 | Simulador HTTP, Angular, Spring Boot y PostgreSQL | Lecturas periódicas de aforo ficticio, historial temporal y alertas. |
| P07 | Spring Security y configuración HTTP | Autorización por roles, validación y cabeceras defensivas para laboratorio local. |

`pr06_p02/` conserva P02/P03; `docs/P04/` conserva los contratos y diagramas históricos.

## Arquitectura P05

```text
Navegador → Angular 16.2.12 + Nginx → /api → Spring Boot 2.7.18 / Java 11 → PostgreSQL 16
```

Nginx entrega la SPA y reenvía `/api` al backend por la red interna Docker. Spring Boot utiliza JPA/JDBC con `ddl-auto=validate`: valida el esquema, pero no crea ni actualiza tablas.

## Tecnologías

| Componente | Versión / uso |
| --- | --- |
| Java / Spring Boot | 11 / 2.7.18 |
| Angular / Angular CLI | 16.2.12 |
| Node.js / npm | 18.20.8 / 10.8.2 en la verificación documentada |
| TypeScript / RxJS | 5.1.x / 7.8.x |
| PostgreSQL | 16 para Docker |
| OpenAPI | 3.0.3 |

La evidencia P05 histórica se ejecutó en PostgreSQL 18.6. El recorrido P06 se verificó con PostgreSQL 16.15 en un contenedor aislado; consulte el [reporte P06](docs/P06/P06_EQUIPO_DSW-E06.md).

## Funcionalidades P05

- Salud pública; sesiones, participantes activos y registros requieren OPERADOR o CONSULTOR.
- Registro manual exclusivamente de `ENTRADA`.
- Validación de IDs positivos, referencias existentes, participante `ACTIVO` y observación opcional de hasta 200 caracteres antes de recortar espacios.
- Rechazo de duplicados; PostgreSQL conserva una restricción `UNIQUE` como protección final de concurrencia.
- Cambio protegido de estado: `PROGRAMADA → EN_CURSO`, `PROGRAMADA → CANCELADA` y `EN_CURSO → FINALIZADA`.
- HTTP Basic local y sin sesión; las escrituras de asistencia, sesiones y telemetría requieren OPERADOR.
- Errores JSON con `codigo` y `mensaje`, sin SQL, trazas ni secretos.

No se implementan `SALIDA`, edición o eliminación de registros, JWT, OAuth ni usuarios persistentes.

## Estructura del incremento P05

```text
PR06/
├── pr06_p02/                 # P02/P03
├── api-spring/               # Backend Spring Boot P05
├── frontend-angular/          # SPA Angular P05
├── docs/P04/                 # Histórico
├── docs/P05/                 # OpenAPI, decisiones y evidencias E2E
├── schema.sql y data.sql      # Esquema y datos ficticios reutilizados
├── compose.yaml               # Frontend + backend + PostgreSQL Docker
└── .env.example              # Plantilla sin secretos
```

## Requisitos y variables de entorno

Para Docker se necesita Docker Engine con Docker Compose y los puertos `4200`, `8080` y `5433` disponibles (o valores alternativos). Para ejecución individual: JDK 11, Maven, Node.js 18 y PostgreSQL accesible.

Para ejecutar P05/P06, cree la configuración local:

```bash
test ! -e .env && (umask 077; cp -n .env.example .env)
```

Complete sólo en `.env` las contraseñas de PostgreSQL y HTTP Basic. Ese archivo está ignorado por Git. Nunca publique contraseñas, encabezados `Authorization` ni URLs con credenciales.

Variables Docker: `PR06_DOCKER_DB_NAME`, `PR06_DOCKER_DB_USER`, `PR06_DOCKER_DB_PASSWORD`, `PR06_DOCKER_BASIC_USER`, `PR06_DOCKER_BASIC_PASSWORD`, `PR06_DOCKER_CONSULTOR_USER`, `PR06_DOCKER_CONSULTOR_PASSWORD`, `PR06_FRONTEND_PORT`, `PR06_BACKEND_PORT` y `PR06_DB_PORT`. El consultor es opcional y requiere configurar ambos valores.

## Ejecución integrada con Docker Compose

Con `.env` completado y el contenido P05 integrado:

```bash
docker compose up -d --build
```

| Servicio | URL |
| --- | --- |
| Angular | http://localhost:4200 |
| API directa | http://localhost:8080/api/health |
| Salud por proxy Angular | http://localhost:4200/api/health |
| PostgreSQL local | localhost:5433 |

Para detener sin borrar datos:

```bash
docker compose stop
# o
docker compose down
```

El volumen `pr06_p05_postgres_data` conserva la base Docker. `docker compose down -v` elimina ese volumen y sus datos; no lo use sobre el proyecto original. `schema.sql`, `data.sql` y el SQL P06 se ejecutan únicamente en la primera inicialización de un volumen vacío.

```bash
docker compose logs -f
docker compose logs -f backend
docker compose logs -f db
```

## HTTP Basic, sesiones y registros

La SPA mantiene las credenciales únicamente en memoria y las usa sólo contra el origen local configurado. HTTP Basic sin TLS es adecuado sólo para laboratorio local; en producción requiere HTTPS y una solución de identidad apropiada.

Flujo: introducir credenciales locales, consultar sesiones y participantes activos y, con OPERADOR, crear una `ENTRADA`. Verifique escrituras únicamente en una base de pruebas aislada. El estado de sesión no condiciona el registro de `ENTRADA`, por compatibilidad con P02/P03.

## API REST

El prefijo es `/api`. El contrato histórico P05 es `docs/P05/openapi.yaml` y no refleja la autorización P07; las rutas nuevas P06 se describen en el reporte P06.

| Método | Ruta | Acceso | Respuestas principales |
| --- | --- | --- | --- |
| `GET` | `/api/health` | Público | `200`, `503`, `500` |
| `GET` | `/api/sesiones`, `/api/participantes`, `/api/registros`, `/api/telemetria` | OPERADOR o CONSULTOR | `200`, `400`, `401`, `500` |
| `POST` | `/api/registros`, `/api/telemetria` | OPERADOR | `201`, `400`, `401`, `403`, `404`, `409`, `500` |
| `PATCH` | `/api/sesiones/{idSesion}/estado` | OPERADOR | `200`, `400`, `401`, `403`, `404`, `409`, `500` |

La salud devuelve `503` si PostgreSQL no está disponible. Las respuestas negativas exponen sólo `codigo` y `mensaje`.

## Persistencia PostgreSQL

Docker usa `pr06_p05_docker` por defecto dentro de un volumen exclusivo: si el volumen ya existe, conserva su base y datos. No se conecta a `pr06_p02` ni a bases aisladas históricas. Los montajes de `schema.sql`, `data.sql` y el SQL P06 son de sólo lectura y se ejecutan únicamente al inicializar un volumen vacío; un volumen P05 previo requiere una actualización P06 separada y respaldada.

## Compilación individual

Backend, con JDK 11:

```bash
JAVA_HOME=/ruta/al/jdk-11 PATH=/ruta/al/jdk-11/bin:$PATH \
  mvn -f api-spring/pom.xml clean package
```

Frontend, con Node 18:

```bash
cd frontend-angular
npm ci
npm run build
```

La ejecución local del backend requiere `DB_URL`, `DB_USER`, `DB_PASSWORD`, `API_BASIC_USER` y `API_BASIC_PASSWORD`. Use una base nueva y aislada para pruebas de escritura; no reinicialice `pr06_p02`.

## Pruebas y evidencias

La evidencia P05 del 28 de octubre de 2026 documenta 42 pruebas backend aprobadas, 29 pruebas Angular aprobadas, builds Maven/Angular correctos y un recorrido E2E Angular → API → PostgreSQL aislado.

La evidencia histórica usó `pr06_p05_test_20261026`, distinta de `pr06_p02`. Sus capturas, respuestas saneadas y consultas SQL están en `docs/P05/evidencias/`. P06 tiene verificación propia en `docs/P06/evidencia/`.

## Referencias técnicas

- `docs/P05/openapi.yaml` y `docs/P05/openapi.json`: contrato REST.
- `docs/P05/P05_DECISIONES_TECNICAS.md`: decisiones técnicas.
- `api-spring/README.md` y `frontend-angular/README.md`: guías por módulo.
- `docs/P05/evidencias/README.md`: índice de pruebas extremo a extremo.
- `docs/P04/`: evidencia histórica.

## Higiene del repositorio

`.gitignore` excluye dependencias, cachés, productos de compilación, secretos, temporales y logs; `.env.example` permanece como plantilla sin credenciales reales.

El historial P05 contiene artefactos generados de Angular en un commit anterior. `.gitignore` impide incorporarlos de nuevo; la historia anterior se conserva como evidencia de trazabilidad. El incremento P06 incluye sólo fuentes, pruebas, documentación y evidencia saneada.
