# P07 — Plantilla de evidencia individual

El criterio **Evidencia individual** de R07 tiene un valor de 2 puntos. Este documento es una plantilla: su existencia y los commits del equipo no acreditan automáticamente la participación de una persona ni garantizan una calificación. Cada integrante debe completarla y validar únicamente lo que realmente hizo o comprobó.

**Estado del criterio: PENDIENTE**, hasta contar con las tres aportaciones individuales y sus evidencias verificables. No se asignan nombres ni responsabilidades a partir de la autoría registrada en Git.

## Evidencia técnica del equipo

Los resultados siguientes provienen de las bitácoras P07 y describen trabajo del equipo. No son atribuciones individuales. Las pruebas con escrituras utilizaron bases aisladas; las capturas temporales no se conservaron.

| Área | Actividades demostrables, archivos y commits | Pruebas y resultados registrados | Defecto y corrección | Decisiones que se deben poder explicar |
|---|---|---|---|---|
| Backend, autenticación, autorización y validaciones | Roles y control de acceso en `api-spring/src/main/java/com/pr06/asistencia/api/config/SecurityConfig.java`; límites en `dto/LecturaIoTDto.java`; pruebas de controladores. Commits `b09bbf3f`, `9d1aa0d9`. | Suite backend: 49 pruebas aprobadas; en integración aislada se comprobaron 200, 201, 400, 401 y 403. | Había autenticación sin autorización efectiva por rol y campos IoT sin límites de longitud. Se restringieron operaciones y se añadieron límites. | Diferencia entre autenticación y autorización; permisos de OPERADOR/CONSULTOR; por qué validar antes de persistir y devolver errores controlados. |
| Frontend Angular, CSP y pruebas de interfaz | Credenciales para consultas en `frontend-angular/src/app/core/services/api.service.ts`; CSP en `frontend-angular/nginx.conf`; build en `frontend-angular/angular.json`; pruebas de navegador en `scripts/verify-p06-browser.cjs`. Commits `b09bbf3f`, `228934e3`, `9d1aa0d9`. | 29 pruebas Angular aprobadas y build de producción correcto; la SPA autenticada mostró telemetría sin eventos CSP observados en el recorrido aislado. | El `onload` generado para CSS crítico fue bloqueado por la CSP; se desactivó `inlineCritical`. El verificador previo capturaba el navegador sin credenciales. | Por qué las consultas envían credenciales al mismo origen; propósito de CSP y motivo para no permitir JavaScript en línea. |
| PostgreSQL, Docker, integración y despliegue | Variables en `compose.yaml` y `.env.example`; verificadores `scripts/verify-p06-compose.py` y `scripts/verify-p06.py`; documentación en `docs/P07/01-evidencia-esquema.md`, `02-evidencia-controles.md` y `03-guia-despliegue.md`. Commits `b09bbf3f`, `228934e3`, `ee0ea3f4`, `9387e094`. | Respaldo y restauración aislada con recuentos coincidentes; integración Compose y simulador P06 con tres emisiones y aviso de desconexión; selección de revisión anterior en clon temporal. | Faltaba `lectura_iot` en la base existente; se respaldó, ensayó y aplicó el SQL P06 de forma controlada. La primera inspección de restricciones falló por un tipo SQL; se corrigió la consulta con `contype::text`. | Por qué la inicialización no se repite en un volumen existente; diferencia entre respaldo y restauración; por qué revertir código no revierte datos ni esquema. |

Fuentes: [evidencia de esquema](01-evidencia-esquema.md), [controles y pruebas](02-evidencia-controles.md) y tabla D01–D09 de la [guía de despliegue](03-guia-despliegue.md). La actualización de la base original fue una operación documentada; no debe presentarse como un cambio de esquema confirmado en un commit Git.

## Plantilla — integrante 1

- **Nombre:** [PENDIENTE]
- **Responsabilidad real acordada:** [PENDIENTE]
- **Trabajo realizado personalmente:** [PENDIENTE: describir acciones concretas y alcance]
- **Evidencia individual:** [PENDIENTE: enlace o referencia verificable a cambios, revisiones, ejecución o explicación propia; indicar fecha y contexto sin secretos]
- **Prueba que realizó o revisó y resultado:** [PENDIENTE: distinguir ejecución propia de resultado del equipo]
- **Reflexión individual:** [PENDIENTE: decisión técnica, dificultad y aprendizaje]
- **Validación del integrante:** [PENDIENTE: confirmación, fecha y medio acordado por el equipo]
- **Estado de acreditación:** PENDIENTE

## Plantilla — integrante 2

- **Nombre:** [PENDIENTE]
- **Responsabilidad real acordada:** [PENDIENTE]
- **Trabajo realizado personalmente:** [PENDIENTE: describir acciones concretas y alcance]
- **Evidencia individual:** [PENDIENTE: enlace o referencia verificable a cambios, revisiones, ejecución o explicación propia; indicar fecha y contexto sin secretos]
- **Prueba que realizó o revisó y resultado:** [PENDIENTE: distinguir ejecución propia de resultado del equipo]
- **Reflexión individual:** [PENDIENTE: decisión técnica, dificultad y aprendizaje]
- **Validación del integrante:** [PENDIENTE: confirmación, fecha y medio acordado por el equipo]
- **Estado de acreditación:** PENDIENTE

## Plantilla — integrante 3

- **Nombre:** [PENDIENTE]
- **Responsabilidad real acordada:** [PENDIENTE]
- **Trabajo realizado personalmente:** [PENDIENTE: describir acciones concretas y alcance]
- **Evidencia individual:** [PENDIENTE: enlace o referencia verificable a cambios, revisiones, ejecución o explicación propia; indicar fecha y contexto sin secretos]
- **Prueba que realizó o revisó y resultado:** [PENDIENTE: distinguir ejecución propia de resultado del equipo]
- **Reflexión individual:** [PENDIENTE: decisión técnica, dificultad y aprendizaje]
- **Validación del integrante:** [PENDIENTE: confirmación, fecha y medio acordado por el equipo]
- **Estado de acreditación:** PENDIENTE

## Guía breve para defender una aportación

1. Identifique un cambio en el que participó realmente y señale el archivo, commit o evidencia de revisión correspondiente.
2. Explique el problema anterior, el propósito del cambio y la decisión técnica tomada.
3. Describa la prueba que ejecutó o revisó, su resultado y sus límites; no presente como propia una ejecución del equipo sin comprobación.
4. Comente una limitación o mejora pendiente y responda preguntas sobre el funcionamiento. No incluya credenciales, datos personales ni respaldos en la evidencia.

Limitaciones compartidas: HTTP Basic sin TLS solo es apropiado para el laboratorio local; la revisión de secretos no fue exhaustiva; el despliegue original y el rollback integral permanecen sin verificar.
