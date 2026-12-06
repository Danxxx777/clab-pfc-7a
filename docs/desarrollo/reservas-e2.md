# Reservas persistentes — incremento 0.4.0

## Alcance implementado

Implemento con perfil `e2`:

| Método | Ruta externa |
|---|---|
| POST | `/api/v1/reservas` |
| GET | `/api/v1/reservas` |
| GET | `/api/v1/reservas/{reservaId}` |
| GET | `/api/v1/reservas/solicitudes?clave=...` |
| GET | `/api/v1/disponibilidades?laboratorioId=...&inicio=...&fin=...` |

Gateway reenvía las mismas rutas a Reservas y conserva `Idempotency-Key`,
`Authorization` y los caracteres escapados de la query. La validación interna
`POST /internal/academico/validar-reserva` existe solo en Identidad,
con sesión y clave interna; no la publico por Gateway.
Las APIs públicas de periodos, asignaturas y docencia siguen diseñadas.

El contrato 0.4.0 distingue 15 operaciones implementadas de 54 diseñadas.
Las seis nuevas son cinco de Reservas y una interna de Identidad.
No implemento cancelación, bloqueos institucionales, barreras, series,
asistencia, feeds de cambios ni Información y Avisos.
Los lectores de todos los roles ven **solo reservas propias**; los alcances
de coordinación, administración de laboratorio y administración global siguen
diseñados. Una consulta individual ajena devuelve 404 sin revelar su existencia.
No presento estos límites como cobertura completa de RF/HU.

## Persistencia y exclusión

Conservo `clab_reserva` y añado `datos TEXT` de forma aditiva; no borro filas
ni invento campos legados. Un registro incompleto produce 409
`DATOS_LEGADOS_INCOMPLETOS` al consultarlo. Sus fechas válidas siguen ocupando
la agenda; si no puedo interpretarlas, rechazo la comprobación con 409.
La versión inicial no tiene cancelaciones: todas las filas conservadas ocupan.

Creo `clab_agenda_lock`, `clab_intento`, `clab_auditoria_reserva` y
`clab_cambio_reserva` en la base propia de Reservas.
Reserva, auditoría, cambio durable y resultado idempotente comparten
transacción. Un fallo del registro de cambio revierte las cuatro escrituras.
El cambio local no equivale a un feed implementado ni a entrega a otro servicio.

Serializo confirmaciones con `SELECT ... FOR UPDATE` sobre una fila **global**
en la base. Dos instancias conectadas a la misma base respetan esa exclusión.
Es más conservadora que el bloqueo por laboratorio del diseño; limita el
paralelismo entre laboratorios y no demuestra rendimiento bajo carga.
La inicialización se orienta a un proceso por servicio; no afirmo migraciones
simultáneas seguras entre réplicas. Reservas debe ser el único escritor de
su agenda: SQL externo o futuros endpoints que omitan el bloqueo rompen la garantía.

Comparo instantes UTC con intervalos `[inicio, fin)`. Los intervalos contiguos
no se solapan. Exijo inicio futuro al crear una reserva nueva y fin posterior.
Disponibilidad es informativa y no bloquea una franja. No genero alternativas:
devuelvo una lista vacía permitida por el contrato.
La página se ordena por instante de inicio e id, con `page >= 0` y `size` de
1 a 100; la implementación inicial ordena en memoria las reservas propias,
no demuestra escalabilidad para volúmenes grandes.

## Dependencias REST y seguridad

Gateway y Reservas consultan sesión y permisos actuales en Identidad.
Para crear, exijo `reservas:crear`; para leer, `reservas:leer`.
El propietario procede del resultado de Identidad, nunca del cuerpo.
Rechazo propiedades desconocidas, incluidos `usuario`, `estado` y `id`.

Identidad comprueba periodo activo y contención temporal, asignatura activa
y relación explícita de docencia del solicitante. Incluso ADMIN_SISTEMA
necesita esa relación para crear: su rol no inventa autorización académica.
No consulto bases de otros servicios directamente.
Laboratorios verifica el token y su alcance local al consultar el catálogo:
el docente necesita asignación al laboratorio o alcance global vigente.

Para una creación nueva consulto Identidad académica y Laboratorios antes
de insertar negocio. Exijo estado `ACTIVO` y capacidad suficiente.
El cliente de Reservas tiene conexión de 2 s, lectura de 2 s y ningún bucle
de reintento. Una caída o timeout de Laboratorios produce 503 sin insertar
reserva, auditoría de éxito, cambio ni resultado idempotente.
Los límites corresponden a fases del cliente HTTP, no a un SLA total de 4 s.
La transacción local tiene timeout de 15 s; no equivale a un deadline HTTP global.

No existe atomicidad distribuida: las referencias y catálogo pueden cambiar
después de consultarlos. No habilito PATCH de estado en Laboratorios;
el cierre coordinado requiere implementar antes las barreras del diseño.
El aprovisionamiento SQL es una operación administrativa explícita, no
un camino concurrente de cierre operativo.

## Aprovisionamiento explícito

No incluyo credenciales ni datos de producción. Conservar los volúmenes;
**no usar `docker compose down -v`**. Reconstruir las imágenes tras publicar.
Conservar puertos, URLs y variables del Compose de Calidad.

La migración de Identidad, versión 1 de `clab_migracion_permiso`, concede
`reservas:leer` y `reservas:crear` una sola vez a los cuatro roles existentes.
No asigna roles a usuarios. No repone una revocación al reiniciar.
Una concesión nueva exige iniciar sesión otra vez porque verifico la
intersección de alcances del JWT con permisos actuales.

Para probar un usuario ya existente, asignar DOCENTE con administración SQL
local de **Identidad**, si no tiene ese rol:

```sql
INSERT INTO clab_usuario_rol (usuario, rol)
VALUES ('USUARIO_REAL', 'DOCENTE');
```

Crear o reutilizar referencias **reales verificadas** en Identidad.
Plantilla: sustituir IDs, nombre y límites Unix UTC antes de ejecutarla;
no es una siembra automática ni representa datos académicos reales:

```sql
INSERT INTO clab_periodo (id, inicio, fin, activo)
VALUES (ID_PERIODO, INICIO_UNIX_UTC, FIN_UNIX_UTC, TRUE);
INSERT INTO clab_asignatura (id, nombre, activo)
VALUES (ID_ASIGNATURA, 'NOMBRE_VERIFICADO', TRUE);
INSERT INTO clab_docencia (usuario, periodo_id, asignatura_id)
VALUES ('USUARIO_REAL', ID_PERIODO, ID_ASIGNATURA);
```

En la base de **Laboratorios**, asignar el catálogo existente al docente
siguiendo `laboratorios-e2.md`; no duplicar filas si ya existe la relación:

```sql
INSERT INTO clab_acceso_laboratorio (usuario, laboratorio_id)
VALUES ('USUARIO_REAL', ID_LABORATORIO);
```

No se crean periodos, materias, docencias o reservas automáticamente al arrancar.
Sin referencias académicas, una creación se rechaza de forma cerrada.
Las restricciones FK pertenecen a cada base; no hay FK entre servicios.

## Idempotencia y demostración manual

Enviar un cuerpo `NuevaReserva` del contrato con fechas futuras y zona explícita,
y `Idempotency-Key` de 8 a 128 caracteres: letras ASCII, dígitos, `.`, `_`, `:` o `-`.
La clave identifica solo POST de creación, por usuario, durante 24 h.
Comparo campos con orden normalizado; no equiparo textos de fecha con offsets
distintos aunque representen el mismo instante. Repetir no extiende el plazo.
Tras expirar, la clave puede representar otro intento; no se borra la reserva.

1. Crear: esperar 201 y `Location`.
2. Repetir misma clave y cuerpo: esperar 200 con el mismo id, sin duplicación.
3. Reutilizar clave con otro cuerpo: esperar 409 `CLAVE_REUTILIZADA`.
4. Consultar `/api/v1/reservas/solicitudes?clave=CLAVE`: esperar el resultado.
5. Intentar otra clave con intervalo ocupado: esperar 409.
6. Detener **solo Laboratorios** y usar otra clave y franja libre: esperar 503.
   Comprobar en la base de Reservas que ninguna de las cuatro tablas creció.
7. Restaurar Laboratorios y repetir la clave fallida: debe poder crear.

Un resultado idempotente existente se reproduce sin volver a consultar
dependencias de negocio; requiere sesión válida y permisos actuales.
Por eso puede responder 200 con Laboratorios caído, sin crear nada nuevo.
Un 404 de consulta de clave no demuestra que una petición concurrente terminó.
No cambiar automáticamente la clave tras perder una respuesta.

## Comprobaciones y límites

Ejecuto 46 pruebas Maven correctas: 10 de Identidad, 12 de Gateway,
9 de Laboratorios y 15 de Reservas (12 nuevas y 3 preexistentes).
La prueba separada comprueba 29 respuestas HTTP contra sus esquemas y dos
respuestas concurrentes por sus estados: 31 llamadas de casos funcionales,
sin contar sondeos de salud. El contrato valida 678 referencias y 981
comprobaciones de ejemplos, además de tres contrapruebas.

Las pruebas de componente usan H2; la prueba separada usa cuatro JAR reales
y tres bases H2 TCP con archivos separados. Compruebo creación, permisos,
referencias académicas reales en Identidad, rechazo de suplantación, idempotencia,
solapamiento, disponibilidad, rollback y persistencia al recrear Reservas.
Ante caída de Laboratorios verifico 503 y conteos SQL sin cambios en las cuatro
tablas. Dos confirmaciones HTTP concurrentes de la misma franja producen
201 y 409, con una sola reserva.
Una prueba adicional sustituye temporalmente Laboratorios por un servidor HTTP
deliberadamente lento: verifico timeout de lectura, una sola consulta y ninguna
escritura. Es un doble de fallo controlado, no un quinto servicio de negocio.

PostgreSQL/Compose y runtime Java 25 exacto siguen pendientes. Mi entorno usa
Temurin 27.0.1.1 con objetivo Java 25. No atribuyo a estas pruebas ejecución
personal, participación en video, mediciones de rendimiento ni aprobación de ADR.
El reporte de Calidad de la base inicial no valida automáticamente este incremento.
