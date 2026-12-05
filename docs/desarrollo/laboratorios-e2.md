# Catálogo ejecutable de Laboratorios — E2

## Alcance

Implemento estas operaciones con el perfil `e2`, detrás del Gateway:

| Método y ruta | Permiso | Alcance adicional |
|---|---|---|
| `GET /api/v1/laboratorios` | `laboratorios:leer` | Solo asignados, salvo acceso global |
| `POST /api/v1/laboratorios` | `laboratorios:gestionar` | `laboratorios:global` |
| `GET /api/v1/laboratorios/{laboratorioId}` | `laboratorios:leer` | Laboratorio asignado o acceso global |
| `PATCH /api/v1/laboratorios/{laboratorioId}` | `laboratorios:gestionar` | Laboratorio asignado o acceso global |

Conservo las rutas de diagnóstico y el modo E1 sin perfil `e2`.
No implemento todavía Equipos, Fallas, cierre/reapertura, barreras ni creación
de reservas. No permito cambiar `estado` mediante PATCH: evito saltar el
protocolo de ADR-001. Creo nuevos laboratorios ACTIVO.
Mantengo los registros legados con `activo=false` como FUERA_DE_SERVICIO,
sin convertir esa lectura en una implementación del trámite de cierre.

## Construcción y compatibilidad

Conservo puertos, JAR, variables y `/health` del bloque inicial.
No cambio Dockerfiles ni Compose de Calidad. Desde la raíz:

```sh
sh ./mvnw -B -ntp clean verify
```

En Windows uso `.\mvnw.cmd -B -ntp clean verify`.
Para Compose uso las instrucciones del README general y las credenciales
locales de `.env`; reconstruyo las imágenes con el código nuevo.
No uso `docker compose down -v` para actualizar: necesito conservar bases
y sesiones. Antes de probar una actualización sobre datos importantes,
obtengo un respaldo de las bases con las herramientas de PostgreSQL.

Gateway usa un cliente HTTP JDK para admitir PATCH y conserva los límites
de conexión de 2 s y lectura de 5 s. Los filtros de los dos servicios admiten
varios alcances en el JWT sin perder la compatibilidad con diagnóstico.
El Gateway conserva 400, 401, 403, 404, 409, 500 y 503 controlados; el backend
también comprueba sesión, permiso y alcance del laboratorio.

## Roles mínimos sin elevación automática

Amplío Identidad con `clab_rol`, `clab_rol_permiso` y `clab_usuario_rol`.
Creo las definiciones iniciales solo cuando el rol no existe; no vuelvo
a conceder permisos retirados al reiniciar.

| Rol | Permisos iniciales de este incremento |
|---|---|
| DOCENTE | `laboratorios:leer` |
| COORDINADOR | `laboratorios:leer` |
| ADMIN_LABORATORIO | `laboratorios:leer`, `laboratorios:gestionar` |
| ADMIN_SISTEMA | Los anteriores y `laboratorios:global` |

Mantengo `diagnostico:leer` para toda sesión válida. **No asigno ningún rol
administrativo automáticamente a la cuenta bootstrap.**
Implemento solo estos permisos de catálogo; no anuncio completa la gestión
de roles y permisos de todos los módulos del contrato.

Al iniciar sesión incluyo los permisos por rol en el JWT. Al verificarlo
intersecto sus alcances con los permisos actuales de la cuenta:

- Retirar un rol o permiso impide nuevas operaciones con ese permiso aunque
  el JWT no haya vencido.
- Una concesión nueva requiere otro login si el permiso no figuraba en el JWT.
- Una revocación no promete deshacer transacciones ya confirmadas.

El aprovisionamiento siguiente es administrativo y explícito; los endpoints
de gestión de roles del contrato siguen diseñados. No publico contraseñas,
hashes o tokens como parte de ese procedimiento.

### Habilitar una cuenta local para demostrar el catálogo

Solo para una cuenta de prueba autorizada, abro PostgreSQL de Identidad:

```sh
docker compose exec db-identidad psql -U clab_identidad_app -d clab_identidad
```

Dentro de `psql`:

```sql
\prompt 'Usuario local de prueba: ' usuario
INSERT INTO clab_usuario_rol (usuario, rol)
SELECT usuario, 'ADMIN_SISTEMA'
FROM clab_usuario
WHERE usuario = :'usuario'
ON CONFLICT DO NOTHING;
```

Si no existe la cuenta, no inserto una asignación ficticia. Compruebo:

```sql
SELECT usuario, rol FROM clab_usuario_rol WHERE usuario = :'usuario';
\q
```

Después obtengo otro token mediante el login del Gateway. El token previo
de diagnóstico no gana permisos automáticamente. No asigno este rol global
a cuentas reales por conveniencia de una demostración.

Para retirar la concesión repito la conexión y el prompt, y ejecuto:

```sql
DELETE FROM clab_usuario_rol
WHERE usuario = :'usuario' AND rol = 'ADMIN_SISTEMA';
```

Con una instancia PostgreSQL externa uso `psql` con su conexión administrativa,
sin añadir contraseñas a argumentos o archivos públicos.

### Acotar administración a un laboratorio

Asigno `ADMIN_LABORATORIO` en Identidad a una cuenta existente, sustituyendo
el rol del ejemplo anterior por ese nombre. No conservo además
ADMIN_SISTEMA si quiero comprobar restricciones.

En la base propietaria de Laboratorios registro el alcance explícito:

```sh
docker compose exec db-laboratorios psql -U clab_laboratorios_app -d clab_laboratorios
```

Dentro de `psql`:

```sql
\prompt 'Usuario existente en Identidad: ' usuario
\prompt 'Identificador del laboratorio existente: ' laboratorio
INSERT INTO clab_acceso_laboratorio (usuario, laboratorio_id)
SELECT :'usuario', id FROM clab_catalogo WHERE id = :laboratorio
ON CONFLICT DO NOTHING;
```

Uso solo un identificador numérico al responder el segundo prompt.
No leo tablas de Identidad desde Laboratorios: el usuario es una referencia
externa validada por su servicio, sin clave foránea entre bases.
Sin alcance global, el listado contiene solo laboratorios asignados;
consultar o modificar otro devuelve 403. Crear un nuevo laboratorio
requiere alcance global, no solo el permiso de modificar uno asignado.

## Solicitudes y resultados

Uso este cuerpo ficticio para crear:

```json
{
  "nombre": "Laboratorio de prueba",
  "ubicacion": "Ubicación ficticia",
  "capacidad": 30,
  "equipamiento": ["Computadores de ejemplo"]
}
```

Espero 201, `Location: /api/v1/laboratorios/{id}` y los datos con `id` y
`estado`. En `PATCH` envío solo los campos a modificar, por ejemplo
`{"capacidad":25}`. No acepto cuerpo vacío, campos desconocidos, `usuario`,
`estado`, valores nulos o capacidad menor que uno. No acepto textos vacíos
ni de más de 250 caracteres.

Uso `page` desde cero y `size` entre 1 y 100. Devuelvo una página vacía
con 200 cuando no hay coincidencias. Devuelvo 404 por un id inexistente
consultado con acceso global, 403 sin permiso o alcance, 401 sin sesión
y 503 si no puedo completar una dependencia.

No imprimo el JWT para usar la API. Adapto el ejemplo Python de
`integracion-e2.md` para que, tras obtenerlo en memoria, envíe una petición
POST/PATCH con JSON a las rutas anteriores. Los esquemas y ejemplos de
`api/openapi.yaml`, versión 0.3.0, son la referencia del contrato.

## Migración y conservación

La migración aditiva se ejecuta al arrancar Laboratorios con `e2`.
Conservo `clab_catalogo` y sus filas; amplío nombre a 250 caracteres y añado
ubicación, capacidad, equipamiento y revisión. Creo tablas locales de
asignaciones, contador transaccional, auditoría, cambios durables y
`clab_schema_version`, que registra la versión 1.

No borro ni reinicializo volúmenes o tablas, no renumero filas y no invento
capacidad, ubicación o equipamiento para datos antiguos. Si faltan esos
campos, la lectura devuelve 409 `DATOS_LEGADOS_INCOMPLETOS`; un PATCH
autorizado puede completarlos explícitamente. Un listado que encuentra una
fila incompleta también devuelve 409; no la oculta como si no existiera.
Conservo su estado operativo anterior al completar sus metadatos.

Tomo el identificador inicial desde el máximo existente al crear el contador.
Después uso la API para insertar: no adelanto ids manualmente por SQL.
La inicialización se orienta a una instancia de cada aplicación en Compose;
no afirmo coordinación de migraciones entre múltiples réplicas.
`/health` exige el registro de migración y una consulta al catálogo.

## Transacción, auditoría y límites

En creación o PATCH persisto catálogo, auditoría y cambio durable dentro de
la misma transacción local. Bloqueo la fila al combinar un PATCH y el
contador al asignar identificadores. Si no puedo persistir el cambio,
no conservo una modificación ni una auditoría de éxito aisladas.

Registro usuario autenticado, fecha UTC real y recurso en la auditoría.
Distingo `LABORATORIO_CREADO` de `LABORATORIO_ACTUALIZADO` en la operación auditada.
Conservo `LABORATORIO_ACTUALIZADO`, revisión y datos del recurso en el
cambio local. El feed de Información y Avisos sigue diseñado: no anuncio
propagación, consumo ni notificaciones implementadas.

El endpoint no implementa idempotencia de creación: no reintento POST
automáticamente. Si se pierde su respuesta, reviso el catálogo antes de
volver a crear para evitar duplicados. El PATCH serializa cambios de una
fila, pero no aplica control de versión de cliente con ETag.

## Comprobaciones

Las pruebas Maven de Laboratorios usan H2 y un doble HTTP de Identidad.
Compruebo CRUD parcial de catálogo, alcance, paginación, entradas inválidas,
auditoría, rollback ante fallo del cambio, migración legada idempotente e
identificadores distintos en creaciones concurrentes. Esas pruebas no son
una ejecución del sistema completo.

Distingo además la comprobación de cuatro JAR con tres bases H2 TCP de
prueba y archivos separados: creación y PATCH por Gateway, permisos y
revocaciones reales en Identidad, rollback, recuperación y persistencia
al recrear procesos. No la presento como PostgreSQL ni Compose.
Ejecuto 31 pruebas Maven correctas: 9 de Identidad, 10 de Gateway, 9 de
Laboratorios y las 3 preexistentes de Reservas, sin fallos ni omisiones.
En los cuatro JAR compruebo 28 llamadas HTTP y sus cuerpos contra el
contrato, además de consultar las tablas de prueba para comprobar rollback.
Valido OpenAPI 0.3.0, 674 referencias y 964 comprobaciones de ejemplos;
mantengo 9 operaciones implementadas y 59 diseñadas.
Estas cantidades no representan pruebas de las operaciones diseñadas.
La prueba de concepto de reservas y las evidencias personales siguen pendientes.
