# P07 — Evidencia sanitizada de controles y pruebas

Resultados de las verificaciones del 27 de noviembre de 2026. Las pruebas con escrituras utilizaron únicamente bases temporales con datos ficticios. Las capturas temporales se eliminaron; no se presentan como evidencia conservada.

| Control o defecto | Estado inicial | Riesgo | Corrección aplicada | Prueba ejecutada | Resultado | Criterio R07 relacionado |
|---|---|---|---|---|---|---|
| Autorización por roles | Existía autenticación Basic, sin reglas efectivas por rol. | Un consultor podría efectuar escrituras; consultas sensibles eran públicas. | Lecturas para OPERADOR y CONSULTOR; escrituras solo para OPERADOR; salud pública. | MockMvc y solicitudes HTTP por Compose aislado. | **VERIFICADO:** consulta 200, anónimo 401, consultor escribiendo 403 y operador escribiendo 201 en base aislada. | OWASP aplicada; pruebas funcionales. |
| Longitud de cadenas IoT | Las cadenas no tenían límites explícitos en el DTO. | Datos excesivos podrían llegar a persistencia. | Límites de 20 caracteres para variable y unidad y 30 para origen; rangos y reglas de negocio conservados. | Pruebas MockMvc de límites y solicitudes reales aisladas. | **VERIFICADO:** cadena excesiva y rango inválido responden 400 controlado. | Validación y datos sensibles; pruebas funcionales. |
| Cabeceras y CORS | Faltaban cabeceras explícitas en Nginx; la SPA usaba proxy mismo-origen. | Menor protección frente a framing y recursos no deseados; riesgo de configuración permisiva entre orígenes. | Cabeceras defensivas y CSP; sin autorización CORS indiscriminada. | Respuestas HTTP de éxito y error y solicitud con origen externo en Compose aislado. | **VERIFICADO:** cabeceras presentes y origen externo sin `Access-Control-Allow-Origin`. | OWASP aplicada; pruebas funcionales. |
| CSP y CSS de Angular | La primera CSP bloqueó un atributo `onload` generado por la optimización de CSS. | Estilos de la SPA podían no cargarse correctamente. | Se desactivó `inlineCritical`, conservando scripts limitados al propio origen. | Build y recorrido de navegador con detección de eventos CSP. | **VERIFICADO:** lectura autenticada visible y sin violaciones CSP observadas en el recorrido posterior. | OWASP aplicada; pruebas funcionales. |
| Datos sensibles y errores | Secretos configurados externamente; los errores ya tenían formato JSON controlado. | Exposición accidental de secretos o detalles internos. | Exclusiones de Git para formatos comunes de respaldo; se conservaron respuestas genéricas. | `git check-ignore`, búsqueda acotada de patrones y pruebas de errores. | **VERIFICADO** para las comprobaciones efectuadas; revisión exhaustiva de secretos **NO_VERIFICADA**. | Validación y datos sensibles. |
| Compatibilidad P06 | El navegador de los verificadores no enviaba credenciales y los scripts escribían evidencia histórica. | Capturas incorrectas o sobrescritura de evidencia anterior. | Credenciales temporales en navegador y artefactos de prueba temporales; consultas autenticadas. | Verificadores aislados con PostgreSQL 16.15. | **VERIFICADO:** lectura, historial, tres emisiones del simulador y aviso de desconexión. | Pruebas funcionales. |
| Pruebas automatizadas | Suite P05/P06 existente. | Regresiones no detectadas. | Pruebas de roles, límites y cabeceras. | Maven con Java 11; Karma/ChromeHeadless; build Angular de producción. | **VERIFICADO:** 49 pruebas backend y 29 frontend aprobadas; build correcto. | Pruebas funcionales. |

La primera ejecución de las pruebas nuevas falló por el orden de argumentos de un `String.format` del constructor de datos de prueba. Se corrigió la prueba y la suite backend completa se repitió satisfactoriamente.

## Límites y pendientes

- **PENDIENTE:** TLS y HSTS conjuntamente para un despliegue HTTPS. HTTP Basic en HTTP se limita al laboratorio local.
- **NO_VERIFICADO:** despliegue integrado del frontend y backend originales sobre el volumen existente; los recorridos completos se ejecutaron en entornos aislados.
- **NO_VERIFICADO:** auditoría exhaustiva de secretos, archivos binarios y dependencias. Una búsqueda acotada no encontró patrones evidentes de claves privadas o tokens.
- **PENDIENTE:** evidencia individual atribuible a cada integrante y guía final de despliegue, limpieza y rollback.
- **NO_VERIFICADO:** configuración integral de Nginx sin privilegios y pruebas de TLS/HSTS.
