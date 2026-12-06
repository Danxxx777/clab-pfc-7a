# Contrato grupal de CLAB — diseño E2

## Alcance y procedencia

Especifico los dieciséis requisitos RF-01–RF-16/HU-01–HU-16 de E1 en
[`api/openapi.yaml`](../../api/openapi.yaml), versión 0.5.0, con OpenAPI 3.0.3.
Uso las historias de `docs/Byron.tex` y los cuatro dominios de ADR-001.
Incorporo el acuerdo de ADR-004 actualizado en `27da839`: 2 s de conexión,
2 s de lectura, un intento automático y 503 antes de escribir una reserva
si falla Laboratorios. No equiparo esos límites con el tiempo total.

Distingo **implementado** de **diseñado** en `x-estado`. Conservo las cinco
interfaces iniciales y cuatro de catálogo; añado cinco de Reservas y una
validación académica interna, renovación y cierre de sesión:
diecisiete operaciones ejecutables. Las otras 52 operaciones describen el diseño,
no están registradas en el Gateway y no demuestran funcionalidad implementada.
El servicio Información y Avisos todavía no tiene módulo ejecutable.

En 0.4.0 implemento confirmación, consultas propias, disponibilidad e
idempotencia según [Reservas persistentes](reservas-e2.md). Uso bloqueo global
en la base, más conservador que la granularidad por laboratorio diseñada.
Los alcances administrativos, bloqueos y barreras siguen pendientes. Las
secciones de diseño que los mencionan no prueban su implementación.

En 0.5.0 implemento [renovación y cierre](seguridad-e2.md): el login añade
refresh, la rotación revoca el access anterior y el cierre afecta solo a
la sesión propia. Las menciones históricas a renovación pendiente se refieren
a la base anterior, no al contrato actual.

No asigno equivalencias numéricas a RF-P01–RF-P04: son identificadores de
arquitectura distintos de los RF/HU funcionales. Mantengo los contratos
individuales de GA-TL-03 sin reemplazarlos ni atribuir su aprobación grupal.

## Reglas REST y compatibilidad

- Uso recursos en plural bajo `/api/v1`, JSON y verbos HTTP según su función.
- Uso `page` desde cero y `size` de 1 a 100; devuelvo `items`, `page`, `size`,
  `totalElements` y `totalPages`. Ordeno establemente por id; Reservas por inicio,id.
- Devuelvo 200 con lista vacía cuando no hay coincidencias; no uso 404 para
  una página vacía. En una consulta con filtro de laboratorio inexistente
  puedo devolver 404 después de comprobar permisos.
- Uso UUID para reservas, bloqueos, avisos y solicitudes; int64 positivo para
  catálogo y referencias académicas. Identifico cuentas por `usuario`.
- Concreto el diseño grupal a partir de la base E2: el identificador de Reserva
  cambia de entero ilustrativo en el contrato individual a UUID, coherente
  con la tabla inicial de E2. Mantengo los nombres `laboratorioId`, `inicio`,
  `fin`, `actividad` y `participantes`; añado `periodoId` y `asignaturaId`.
  No mezclo ese formato con `codLaboratorio` o `fechaReserva` de otra propuesta.
  Las propuestas individuales no eran servidores operativos ni contratos
  adoptados; no afirmo compatibilidad de clientes que las usen.
- Uso fecha-hora ISO 8601 con zona y franjas `[inicio,fin)`. En horarios académicos
  uso hora local y `America/Guayaquil`. Exijo fin posterior a inicio en negocio;
  un esquema estático no comprueba todas las reglas temporales o concurrencia.
- Mantengo errores con `codigo` obligatorio. `mensaje`, `detalles` y
  `alternativas` son opcionales para conservar las respuestas actuales.
  Distingo 400, 401, 403, 404, 409, 410, 429, 500 y 503 según cada operación.
- Obtengo propietario y responsable de la sesión, nunca de un campo editable.
  No expongo passwords, hashes, claves o tokens en consultas ni feeds.
- Documento reservas individuales. Las recurrencias semestrales del legado
  quedan fuera del alcance explícito de las historias de E1 usadas aquí;
  no anuncio su implementación ni su compatibilidad con el contrato individual.

## Tres operaciones representativas

### Emisión de sesión: implementada

`POST /api/v1/auth/token` recibe `usuario` y `password`. Devuelve 200,
JWT Bearer y `expires_in=900`, con `Cache-Control: no-store`.
Rechazo credenciales incorrectas con 401 y campos obligatorios ausentes con 400.
Devuelvo además `refresh_token` opaco, persistido solo como hash. La renovación
rota ambos tokens y revoca el access anterior en una transacción; el cierre
de sesión propia devuelve 204. Detallo plazos y límites en
[seguridad E2](seguridad-e2.md).

### Confirmación de reserva: implementada con alcance inicial

`POST /api/v1/reservas` recibe laboratorio, franja, actividad, cantidad de
participantes y referencias académicas. Exijo `Idempotency-Key`, conservada
24 h por usuario y operación. Una creación nueva devuelve 201 y Location;
repetir igual clave y cuerpo devuelve 200 con el mismo recurso; otro cuerpo,
409. Si pierdo la respuesta, consulto `GET /api/v1/reservas/solicitudes?clave=...`
antes de repetir. No interpreto un timeout como rollback.

Consulto catálogo y permisos por sus interfaces, sin SQL entre bases.
Uso un bloqueo global en la base de Reservas, más conservador que la
granularidad por laboratorio diseñada. Compruebo solapamiento y registro
reserva, auditoría, cambio y resultado idempotente en una transacción local.
Identidad valida periodo, asignatura y docencia mediante REST interno.
Si Laboratorios falla, devuelvo 503 antes de escribir la reserva.
Compruebo ese caso con cuatro JAR y H2 TCP; no lo doy por validado con
PostgreSQL/Compose ni por el GET de diagnóstico.
Bloqueos, cancelaciones y barreras siguen diseñados.
Devuelvo 409 por conflicto y alternativas, incluso una lista vacía.

### Disponibilidad: implementada con alcance inicial

`GET /api/v1/disponibilidades` recibe `laboratorioId`, `inicio` y `fin`.
Devuelvo 200 con disponibilidad, motivos y alternativas vacías; una reserva
o estado no operativo puede dejar `disponible=false`. Bloqueos y barreras
siguen diseñados. Devuelvo 503
si no puedo consultar una dependencia. No garantizo que una franja consultada
siga libre cuando se confirme la reserva.

Los cuerpos completos, parámetros, ejemplos y códigos constan en OpenAPI.
Los datos de ejemplo son ficticios y no representan resultados reales.

## Permisos y emisión

Documento los roles DOCENTE, COORDINADOR, ADMIN_LABORATORIO y ADMIN_SISTEMA.
Las operaciones declaran el permiso en `x-permiso`; el control debe combinar
permiso y alcance sobre el recurso, no solo un rol global.
En el diseño objetivo, docente consulta y cancela sus reservas; coordinación actúa en carreras
autorizadas; administración de laboratorio en laboratorios asignados;
administración del sistema gestiona roles, bloqueos y auditoría.
El destinatario de notificaciones solo accede a sus avisos.

La base emite `diagnostico:leer` y permisos de catálogo y Reservas por roles asignados
explícitamente. Identidad intersecta los permisos del JWT con los permisos
actuales; un rol revocado deja de autorizar nuevas peticiones con ese token.
La cuenta bootstrap no recibe roles administrativos automáticamente. La
gestión de roles por API y las cuentas técnicas siguen diseñadas; renovación
y cierre de sesión propia están implementados. Todos los roles consultan
solo sus propias reservas; no implemento aún sus alcances administrativos.
Detallo el aprovisionamiento y las asignaciones
locales en [catálogo ejecutable](laboratorios-e2.md).
La clave interna y JWT se exigen conjuntamente en las interfaces internas;
no publico esas rutas en Gateway.

## Cambios durables sin broker

Concreto las interfaces I10–I12 de ADR-001 mediante feeds por origen.
El origen persiste dato, auditoría y cambio en una transacción; Información
y Avisos consulta el feed, deduplica por `(origen,id)` y confirma proyección
y cursor en su propia transacción. Si cae el consumidor, conserva el cursor
y reanuda al volver; no bloqueo la confirmación de reservas por esa caída.

Propongo retención mínima de 30 días, lotes de hasta 100 y 410 ante cursor
expirado, con resincronización autorizada. Esos parámetros concretan el
contrato propuesto; no los atribuyo a una decisión de Arquitectura ya aprobada.
Cada respuesta HTTP es sincrónica aunque la proyección sea diferida.
No incorporo Kafka ni RabbitMQ ni describo entrega exactamente una vez.

Especifico cada tipo de cambio con un esquema `oneOf` que fija `tipo` y
el esquema de `datos`, además del envoltorio con id, secuencia, origen,
revisión, fecha y auditoría. Documento productores en `x-cambios-durables`;
el consumidor es Información y Avisos. Un conflicto puede generar un aviso
de rechazo sin insertar una reserva: no lo confundo con una auditoría de
confirmación exitosa. Todo el mecanismo de feeds continúa diseñado.

Para I13 uso comandos con solicitudId y revisión, consulta de resultado y
deduplicación durante el trámite y 30 días después. No vuelvo a consultar
Laboratorios desde el manejador de barrera y no retiro bloqueos ajenos.

## Validación reproducible

Desde la raíz, con Python 3 y un entorno virtual local:

```sh
python3 -m venv .venv-openapi
.venv-openapi/bin/python -m pip install -r scripts/requirements-openapi.txt
.venv-openapi/bin/python scripts/validar_openapi.py
```

En Windows uso `.venv-openapi\\Scripts\\python.exe` en las dos últimas órdenes.
También puedo usar `uv run --with-requirements scripts/requirements-openapi.txt python scripts/validar_openapi.py`.
No subo el entorno virtual. Las versiones de las cuatro dependencias directas
quedan fijadas en `scripts/requirements-openapi.txt`.

Compruebo estructura OpenAPI, referencias locales, ejemplos de parámetros,
solicitudes, respuestas y cabeceras, operationId únicos, permisos y estado
por operación, cobertura RF/HU, inventario de diecisiete operaciones ejecutables y
parámetros de ADR-004. Incluyo tres contrapruebas: laboratorio ausente,
participantes cero y propietario inyectado en NuevaReserva.
La validación estática no prueba servidores, transacciones, autorización
efectiva, concurrencia, PostgreSQL ni Compose.

## Inventario de operaciones

En `x-destino` identifico el módulo propietario; no implica que todas las rutas
estén implementadas o publicadas. Las internas usan el servidor específico,
no la URL del Gateway.

| Método y ruta | operationId | Servicio | Estado | RF |
|---|---|---|---|---|
| `GET /health` | `saludGateway` | gateway | implementado | Infraestructura |
| `POST /api/v1/auth/token` | `emitirToken` | identidad | implementado | RF-01 |
| `GET /api/v1/laboratorios/info` | `informacionLaboratorios` | laboratorios | implementado | RF-01, RF-02 |
| `GET /api/v1/reservas/comunicacion` | `comunicacionReservas` | reservas | implementado | RF-01, RF-02 |
| `POST /api/v1/auth/renovaciones` | `renovarSesion` | identidad | implementado | RF-01 |
| `DELETE /api/v1/auth/sesion` | `cerrarSesion` | identidad | implementado | RF-01 |
| `POST /internal/auth/verificar` | `verificarSesionInterna` | identidad | implementado | RF-01, RF-02 |
| `GET /api/v1/usuarios` | `listarUsuarios` | identidad | diseñado | RF-02 |
| `POST /api/v1/usuarios` | `crearUsuario` | identidad | diseñado | RF-01, RF-02 |
| `GET /api/v1/usuarios/{usuario}` | `consultarUsuario` | identidad | diseñado | RF-02 |
| `PATCH /api/v1/usuarios/{usuario}` | `actualizarUsuario` | identidad | diseñado | RF-02 |
| `PUT /api/v1/usuarios/{usuario}/roles` | `asignarRoles` | identidad | diseñado | RF-02 |
| `GET /api/v1/roles` | `listarRoles` | identidad | diseñado | RF-02 |
| `PUT /api/v1/roles/{rol}/permisos` | `asignarPermisos` | identidad | diseñado | RF-02 |
| `GET /api/v1/laboratorios` | `listarLaboratorios` | laboratorios | implementado | RF-03 |
| `POST /api/v1/laboratorios` | `crearLaboratorio` | laboratorios | implementado | RF-03 |
| `GET /api/v1/laboratorios/{laboratorioId}` | `consultarLaboratorio` | laboratorios | implementado | RF-03, RF-04 |
| `PATCH /api/v1/laboratorios/{laboratorioId}` | `actualizarLaboratorio` | laboratorios | implementado | RF-03 |
| `POST /api/v1/laboratorios/{laboratorioId}/cierres` | `solicitarCierre` | laboratorios | diseñado | RF-03, RF-11 |
| `POST /api/v1/laboratorios/{laboratorioId}/reaperturas` | `solicitarReapertura` | laboratorios | diseñado | RF-03, RF-11 |
| `GET /api/v1/laboratorios/operaciones/{solicitudId}` | `consultarOperacionLaboratorio` | laboratorios | diseñado | RF-03, RF-11 |
| `GET /api/v1/equipos` | `listarEquipos` | laboratorios | diseñado | RF-07, RF-08 |
| `POST /api/v1/equipos` | `crearEquipo` | laboratorios | diseñado | RF-07 |
| `GET /api/v1/equipos/{equipoId}` | `consultarEquipo` | laboratorios | diseñado | RF-07, RF-08 |
| `PUT /api/v1/equipos/{equipoId}/estado` | `cambiarEstadoEquipo` | laboratorios | diseñado | RF-08, RF-14 |
| `GET /api/v1/equipos/{equipoId}/estados` | `listarEstadosEquipo` | laboratorios | diseñado | RF-08 |
| `GET /api/v1/fallas` | `listarFallas` | laboratorios | diseñado | RF-09, RF-10 |
| `POST /api/v1/fallas` | `reportarFalla` | laboratorios | diseñado | RF-09 |
| `GET /api/v1/fallas/{fallaId}` | `consultarFalla` | laboratorios | diseñado | RF-09, RF-10 |
| `GET /api/v1/fallas/{fallaId}/seguimientos` | `listarSeguimientos` | laboratorios | diseñado | RF-10 |
| `POST /api/v1/fallas/{fallaId}/seguimientos` | `registrarSeguimiento` | laboratorios | diseñado | RF-10, RF-14 |
| `GET /api/v1/reservas` | `listarReservas` | reservas | implementado | RF-05 |
| `POST /api/v1/reservas` | `crearReserva` | reservas | implementado | RF-04, RF-05, RF-06, RF-16 |
| `GET /api/v1/reservas/{reservaId}` | `consultarReserva` | reservas | implementado | RF-05 |
| `PATCH /api/v1/reservas/{reservaId}` | `cancelarReserva` | reservas | diseñado | RF-05, RF-14 |
| `GET /api/v1/reservas/solicitudes` | `consultarIntentoReserva` | reservas | implementado | RF-05 |
| `GET /api/v1/disponibilidades` | `consultarDisponibilidad` | reservas | implementado | RF-04, RF-06 |
| `GET /api/v1/bloqueos` | `listarBloqueos` | reservas | diseñado | RF-11 |
| `POST /api/v1/bloqueos` | `crearBloqueo` | reservas | diseñado | RF-11, RF-14, RF-15 |
| `GET /api/v1/bloqueos/{bloqueoId}` | `consultarBloqueo` | reservas | diseñado | RF-11 |
| `PATCH /api/v1/bloqueos/{bloqueoId}` | `retirarBloqueo` | reservas | diseñado | RF-11, RF-14 |
| `GET /api/v1/reservas/{reservaId}/asistencias` | `listarAsistencias` | reservas | diseñado | RF-12 |
| `PUT /api/v1/reservas/{reservaId}/asistencias/{estudianteId}` | `registrarAsistencia` | reservas | diseñado | RF-12, RF-14 |
| `GET /api/v1/carreras` | `listarCarreraAcademico` | identidad | diseñado | RF-16 |
| `POST /api/v1/carreras` | `crearCarreraAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/carreras/{carreraId}` | `consultarCarreraAcademico` | identidad | diseñado | RF-16 |
| `PUT /api/v1/carreras/{carreraId}` | `actualizarCarreraAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/asignaturas` | `listarAsignaturaAcademico` | identidad | diseñado | RF-16 |
| `POST /api/v1/asignaturas` | `crearAsignaturaAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/asignaturas/{asignaturaId}` | `consultarAsignaturaAcademico` | identidad | diseñado | RF-16 |
| `PUT /api/v1/asignaturas/{asignaturaId}` | `actualizarAsignaturaAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/periodos` | `listarPeriodoAcademico` | identidad | diseñado | RF-16 |
| `POST /api/v1/periodos` | `crearPeriodoAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/periodos/{periodoId}` | `consultarPeriodoAcademico` | identidad | diseñado | RF-16 |
| `PUT /api/v1/periodos/{periodoId}` | `actualizarPeriodoAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/horarios` | `listarHorarioAcademico` | identidad | diseñado | RF-16 |
| `POST /api/v1/horarios` | `crearHorarioAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/horarios/{horarioId}` | `consultarHorarioAcademico` | identidad | diseñado | RF-16 |
| `PUT /api/v1/horarios/{horarioId}` | `actualizarHorarioAcademico` | identidad | diseñado | RF-16 |
| `GET /api/v1/reportes/uso` | `consultarReporteUso` | informacion | diseñado | RF-13 |
| `GET /api/v1/auditoria` | `consultarAuditoria` | informacion | diseñado | RF-14 |
| `GET /api/v1/notificaciones` | `listarNotificaciones` | informacion | diseñado | RF-15 |
| `PATCH /api/v1/notificaciones/{avisoId}` | `marcarAvisoLeido` | informacion | diseñado | RF-15 |
| `PUT /internal/v1/reservas/barreras/{laboratorioId}` | `aplicarBarreraOperativa` | reservas | diseñado | RF-03, RF-11 |
| `GET /internal/v1/reservas/operaciones/{solicitudId}` | `consultarResultadoBarrera` | reservas | diseñado | RF-03, RF-11 |
| `GET /internal/v1/identidad/cambios` | `consultarCambiosIdentidad` | identidad | diseñado | RF-02, RF-14, RF-16 |
| `GET /internal/v1/laboratorios/cambios` | `consultarCambiosLaboratorios` | laboratorios | diseñado | RF-03, RF-08, RF-09, RF-10, RF-14, RF-15 |
| `GET /internal/v1/reservas/cambios` | `consultarCambiosReservas` | reservas | diseñado | RF-05, RF-06, RF-11, RF-12, RF-14, RF-15 |
| `POST /internal/academico/validar-reserva` | `validarReferenciasReserva` | identidad | implementado | RF-05 |

## Índice de requisitos para contrastar el contrato

### RF-01 / HU-01 — Autenticación

Servicios: identidad, laboratorios, reservas. Operaciones del inventario:

`emitirToken`, `informacionLaboratorios`, `comunicacionReservas`, `renovarSesion`, `cerrarSesion`, `verificarSesionInterna`, `crearUsuario`.

### RF-02 / HU-02 — Permisos por rol

Servicios: identidad, laboratorios, reservas. Operaciones del inventario:

`informacionLaboratorios`, `comunicacionReservas`, `verificarSesionInterna`, `listarUsuarios`, `crearUsuario`, `consultarUsuario`, `actualizarUsuario`, `asignarRoles`, `listarRoles`, `asignarPermisos`, `consultarCambiosIdentidad`.

### RF-03 / HU-03 — Catálogo de laboratorios

Servicios: laboratorios, reservas. Operaciones del inventario:

`listarLaboratorios`, `crearLaboratorio`, `consultarLaboratorio`, `actualizarLaboratorio`, `solicitarCierre`, `solicitarReapertura`, `consultarOperacionLaboratorio`, `aplicarBarreraOperativa`, `consultarResultadoBarrera`, `consultarCambiosLaboratorios`.

### RF-04 / HU-04 — Disponibilidad

Servicios: laboratorios, reservas. Operaciones del inventario:

`consultarLaboratorio`, `crearReserva`, `consultarDisponibilidad`.

### RF-05 / HU-05 — Gestión de reservas

Servicios: identidad, reservas. Operaciones del inventario:

`listarReservas`, `crearReserva`, `consultarReserva`, `cancelarReserva`, `consultarIntentoReserva`, `consultarCambiosReservas`, `validarReferenciasReserva`.

### RF-06 / HU-06 — Conflictos

Servicios: reservas. Operaciones del inventario:

`crearReserva`, `consultarDisponibilidad`, `consultarCambiosReservas`.

### RF-07 / HU-07 — Inventario

Servicios: laboratorios. Operaciones del inventario:

`listarEquipos`, `crearEquipo`, `consultarEquipo`.

### RF-08 / HU-08 — Estado de equipos

Servicios: laboratorios. Operaciones del inventario:

`listarEquipos`, `consultarEquipo`, `cambiarEstadoEquipo`, `listarEstadosEquipo`, `consultarCambiosLaboratorios`.

### RF-09 / HU-09 — Reporte de fallas

Servicios: laboratorios. Operaciones del inventario:

`listarFallas`, `reportarFalla`, `consultarFalla`, `consultarCambiosLaboratorios`.

### RF-10 / HU-10 — Seguimiento de fallas

Servicios: laboratorios. Operaciones del inventario:

`listarFallas`, `consultarFalla`, `listarSeguimientos`, `registrarSeguimiento`, `consultarCambiosLaboratorios`.

### RF-11 / HU-11 — Bloqueos

Servicios: laboratorios, reservas. Operaciones del inventario:

`solicitarCierre`, `solicitarReapertura`, `consultarOperacionLaboratorio`, `listarBloqueos`, `crearBloqueo`, `consultarBloqueo`, `retirarBloqueo`, `aplicarBarreraOperativa`, `consultarResultadoBarrera`, `consultarCambiosReservas`.

### RF-12 / HU-12 — Asistencia

Servicios: reservas. Operaciones del inventario:

`listarAsistencias`, `registrarAsistencia`, `consultarCambiosReservas`.

### RF-13 / HU-13 — Reportes de uso

Servicios: informacion. Operaciones del inventario:

`consultarReporteUso`.

### RF-14 / HU-14 — Auditoría

Servicios: identidad, informacion, laboratorios, reservas. Operaciones del inventario:

`cambiarEstadoEquipo`, `registrarSeguimiento`, `cancelarReserva`, `crearBloqueo`, `retirarBloqueo`, `registrarAsistencia`, `consultarAuditoria`, `consultarCambiosIdentidad`, `consultarCambiosLaboratorios`, `consultarCambiosReservas`.

### RF-15 / HU-15 — Avisos internos

Servicios: informacion, laboratorios, reservas. Operaciones del inventario:

`crearBloqueo`, `listarNotificaciones`, `marcarAvisoLeido`, `consultarCambiosLaboratorios`, `consultarCambiosReservas`.

### RF-16 / HU-16 — Información académica

Servicios: identidad, reservas. Operaciones del inventario:

`crearReserva`, `listarCarreraAcademico`, `crearCarreraAcademico`, `consultarCarreraAcademico`, `actualizarCarreraAcademico`, `listarAsignaturaAcademico`, `crearAsignaturaAcademico`, `consultarAsignaturaAcademico`, `actualizarAsignaturaAcademico`, `listarPeriodoAcademico`, `crearPeriodoAcademico`, `consultarPeriodoAcademico`, `actualizarPeriodoAcademico`, `listarHorarioAcademico`, `crearHorarioAcademico`, `consultarHorarioAcademico`, `actualizarHorarioAcademico`, `consultarCambiosIdentidad`.

La correspondencia representa cobertura de diseño. No presento los dieciséis
requisitos como implementados: incluso RF-01 y RF-02 solo tienen una base
mínima ejecutable y funciones diseñadas adicionales.

## Incremento ejecutable de catálogo

Implemento `GET/POST /api/v1/laboratorios` y
`GET/PATCH /api/v1/laboratorios/{laboratorioId}` con alcance por usuario,
auditoría y cambio durable transaccionales. No publico todavía el feed.
No permito cambiar `estado` por PATCH; conservo el protocolo de barreras
como diseño pendiente. El inventario completo actual distingue 17 operaciones
implementadas y 52 diseñadas; los resultados de cada incremento no son acumulables
como si probaran todas esas operaciones.
Los datos legados incompletos producen 409 hasta completar sus campos
explícitamente, sin inventar ubicación, capacidad o equipamiento.
