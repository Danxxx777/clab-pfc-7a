# Ciclo de sesión y resiliencia — incremento 0.5.0

## Operaciones y compatibilidad

Implemento `POST /api/v1/auth/renovaciones` y `DELETE /api/v1/auth/sesion`
en Identidad y las publico por Gateway. El login conserva sus campos y añade
`refresh_token`. Los clientes con validación cerrada deben usar el contrato
0.5.0; los que descartan campos desconocidos pueden seguir usando el JWT.
El inventario distingue 17 operaciones implementadas de 52 diseñadas.

La migración crea `clab_renovacion` en la base propia de Identidad.
Conservo usuarios, roles, sesiones y referencias académicas existentes.
Los JWT anteriores siguen verificándose y pueden cerrar su propia sesión;
necesitan otro login para obtener un refresh, no lo invento para ellos.
No asigno privilegios ni repongo permisos revocados.
Mantengo variables, puertos, salud y Compose/Dockerfiles de Calidad.

No implemento OAuth/OIDC completo, detección de robo de refresh, revocación
por familia, cierre de todos los logins, bloqueo por intentos fallidos,
rotación de claves de firma, TLS ni un proveedor externo de identidad.

## Emisión y almacenamiento

Conservo BCrypt y JWT HS256 de 900 s, emisor `clab-identidad` y audiencia
`clab-api`. Solo Identidad usa el secreto JWT. Gateway y servicios verifican
sesión y permisos por REST con una clave interna independiente; no basta
una firma local válida.

Genero un refresh opaco con 32 bytes de `SecureRandom`, Base64 URL sin padding
(43 caracteres). Persisto **solo SHA-256**, sesión, vencimiento y marca de consumo.
La entropía aleatoria, no el coste de SHA-256, impide adivinarlo.
Entrego el valor sin hash solo en la respuesta y no lo registro en logs.
Sesión y hash se insertan en una transacción.
Su plazo absoluto es 24 h desde el login, sin extensión al rotar.

Login, renovación y cierre llevan `Cache-Control: no-store` tanto en Identidad
como en Gateway. Los errores controlados tampoco deben guardarse en caché.
No poner tokens en URLs, historial de comandos, capturas o resultados publicados.
El cliente debe proteger ambos tokens: no implemento almacenamiento seguro
del lado del navegador.

## Renovación y cierre

Recibo solo `{"refresh_token":"..."}` sin exigir access vigente.
Busco el hash y bloqueo primero sesión, después refresh. Compruebo usuario
activo, sesión no revocada, refresh no consumido y plazo vigente.
La expiración del JWT no impide renovar con un refresh válido.

En la misma transacción consumo refresh, revoco la sesión del JWT anterior y
emito una pareja nueva con permisos actuales, conservando el plazo absoluto.
Un fallo al emitir el sucesor revierte todo. Dos renovaciones concurrentes
producen un solo éxito y un 401. Reutilizar un refresh consumido devuelve 401.
No revoco automáticamente otros sucesores al detectar reutilización.

La rotación no es idempotente: si se pierde su respuesta después del commit,
se necesita otro login. No renovar en paralelo desde varias pestañas.
Una concesión puede reflejarse en el JWT renovado; una revocación se aplica
también al verificar JWT ya emitidos.

DELETE exige JWT vigente y sesión propia activa, no rol administrativo.
`x-permiso: sesion:propia` expresa propiedad, no un scope asignado por rol.
Revoco sesión y consumo sus refresh en una transacción. Devuelvo 204 sin cuerpo
y no afecto otros logins. Gateway y servicios deniegan después ese JWT con 401.
Repetir un cierre o usar access expirado devuelve 401; no prometo idempotencia.
Descartar tokens localmente no revoca el servidor.

Renovación y cierre bloquean en el mismo orden. Si el cierre gana, renovar
falla. Si la rotación ya ganó, el access anterior no puede cerrar al sucesor.
El cliente debe cerrar su pareja actual y serializar ambas operaciones.
Una operación de negocio ya autorizada puede terminar mientras se cierra
la sesión; no prometo revocación distribuida instantánea.

## Llamadas críticas y fallos visibles

| Llamada | Conexión / lectura | Intentos de aplicación | Fallo |
|---|---|---|---|
| Gateway → Identidad (login, renovación, cierre, verificación) | 2 s / 5 s | 1 | 503; sin autorización por defecto. |
| Gateway → Laboratorios o Reservas | 2 s / 5 s | 1 | 503; timeout no demuestra rollback del destino. |
| Laboratorios o Reservas → Identidad (sesión) | 2 s / 2 s | 1 | 503 sin continuar el endpoint. |
| Reservas → Identidad (referencias académicas) | 2 s / 2 s | 1 | 503 antes de escribir negocio. |
| Reservas → Laboratorios (catálogo o diagnóstico) | 2 s / 2 s | 1 | 503; creación nueva sin reserva, auditoría, cambio ni resultado idempotente. |

Los límites son de fases HTTP, no timeout total ni SLA. No añado reintentos
de aplicación ni circuit breaker. Su umbral, ventana y recuperación requieren
acuerdo con Arquitectura; no cambio ADR-004 ni presento esa decisión como aprobada.
No describo los reintentos internos de transporte como tolerancia de negocio.

La transacción de sesión tiene timeout de 10 s y Reservas, 15 s. No son
deadlines globales ni garantizan interrumpir toda operación de red/JDBC.
No fijo aquí límites de conexión/red de PostgreSQL; siguen por comprobar
en el despliegue real. La salud consulta la base, no todas las dependencias REST.

Gateway puede perder una respuesta aunque el destino haya hecho commit.
En creación de Reservas, consultar la clave idempotente y repetir misma clave
y cuerpo, nunca generar otra automáticamente. En rotación con respuesta perdida,
hacer otro login. No aplicar reintentos ciegos a operaciones con efectos.

## Comprobaciones asistidas

Ejecuto 56 pruebas Maven: 18 Identidad, 14 Gateway, 9 Laboratorios y 15 Reservas.
Las nuevas cubren rotación, reutilización, expiración, usuario inactivo,
permisos actuales, cierre selectivo, concurrencia y rollback de rotación.

La prueba con cuatro JAR y tres bases H2 TCP conserva la regresión de Reservas
y añade sesiones: 48 respuestas contrastadas con el contrato, incluido 204
sin cuerpo, y dos pares concurrentes por sus estados. Son 52 llamadas
funcionales, sin contar sondeos de salud.
Verifico refresh persistente al recrear Identidad, JWT cerrado rechazado por
Gateway y servicio, y 503 de renovación/cierre con Identidad caída.
No guardo tokens ni contraseñas en resultados.

Conservo caída real de Laboratorios y lectura lenta con doble HTTP controlado:
una consulta, 503 y conteos SQL sin escrituras nuevas. El doble no representa
otro servicio de negocio. OpenAPI valida 678 referencias, 983 comprobaciones
de ejemplos y tres contrapruebas; no ejecuta las 52 operaciones diseñadas.

Uso Temurin 27.0.1.1 con objetivo Java 25. PostgreSQL/Compose, Java 25 exacto,
TLS y carga siguen pendientes. Las pruebas no representan ejecución personal,
participación en video ni aprobación de Arquitectura.

## Demostración manual

Desde un cliente local que no registre secretos:

1. Login por Gateway; conservar access y refresh en memoria.
2. Renovar con refresh: esperar 200 y guardar ambos sucesores.
3. Comprobar que access anterior y refresh consumido devuelven 401.
4. Consultar un endpoint autorizado con access nuevo: esperar 200.
5. Cerrar con access nuevo: esperar 204 sin cuerpo.
6. Consultar y renovar con los tokens cerrados: esperar 401.
7. Confirmar que otro login independiente sigue válido.

No publicar tokens en terminales grabadas o capturas. Reconstruir imágenes
conservando volúmenes; no usar `docker compose down -v`.
