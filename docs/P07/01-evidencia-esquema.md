# P07 — Evidencia de esquema de telemetría

Esta bitácora resume las comprobaciones realizadas antes de los controles de seguridad. No incluye el respaldo, credenciales, ubicaciones privadas ni registros individuales.

## Diagnóstico y ensayo

- **VERIFICADO:** la base utilizada por el proyecto tenía las seis tablas originales y carecía de `public.lectura_iot`. El SQL P06 estaba previsto para la inicialización de un volumen nuevo; Spring Boot no lo ejecutaba automáticamente sobre la base existente.
- **VERIFICADO:** antes de actualizar el esquema se generó un respaldo lógico fuera del repositorio y se comprobó su integridad de formato con `pg_restore --list` y su hash. Esa comprobación, por sí sola, no demuestra que una restauración funcione.
- **VERIFICADO:** se restauró el respaldo en PostgreSQL temporal. Los esquemas y recuentos de las seis tablas originales coincidieron con los observados en la base de origen.
- **VERIFICADO:** en el entorno aislado, `psql -X -1 -v ON_ERROR_STOP=1` ejecutó exclusivamente `docs/P06/01-telemetria.sql`. Se inspeccionaron nueve columnas, cuatro restricciones CHECK, una clave primaria, una UNIQUE, dos claves foráneas y tres índices. Una segunda ejecución no modificó la definición ni los recuentos originales en ese entorno.

Una consulta de inspección falló inicialmente al concatenar `pg_constraint.contype` con texto. Se corrigió la consulta de solo lectura mediante `contype::text` y se repitió el ensayo. El error no correspondía al SQL P06.

## Actualización de la base original

- **VERIFICADO:** tras confirmar el destino y repetir el ensayo satisfactoriamente, se aplicó exclusivamente el SQL P06 en una transacción con detención ante errores.
- **VERIFICADO:** la definición resultante de `lectura_iot` coincidió con la ensayada y los esquemas y recuentos de las seis tablas originales permanecieron iguales.
- **VERIFICADO:** no se insertaron lecturas durante esta actualización. Se retiraron los recursos temporales del ensayo; se conservó el volumen original.
- **NO_VERIFICADO en esta etapa:** no se ejecutaron peticiones HTTP de telemetría contra la base original. Los recorridos funcionales posteriores usaron bases aisladas.

La base P05 existente requiere una actualización separada; los scripts de inicialización Docker no se vuelven a ejecutar automáticamente sobre un volumen previamente inicializado. `IF NOT EXISTS` evita crear objetos homónimos, pero no verifica que una definición preexistente sea correcta.
