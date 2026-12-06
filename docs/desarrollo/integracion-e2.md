# Base ejecutable de E2

Esta guía reúne construcción y despliegue del estado actual 0.5.0.
Conservo por separado la procedencia de la comprobación inicial 0.1.0.
Los incrementos se detallan en [catálogo](laboratorios-e2.md),
[Reservas](reservas-e2.md) y [sesión/resiliencia](seguridad-e2.md).
El [cierre de Desarrollo](cierre-e2.md) resume pendientes y demostración.

## Alcance

Incorporo Gateway e Identidad al proyecto Maven y conservo los dos endpoints
de diagnóstico de E1. Incorporo un perfil `e2` en Laboratorios y Reservas
para exigir autorización y conectarse a bases independientes. Sin ese perfil,
conservo el modo de diagnóstico local de E1, sin autenticación ni persistencia:
no lo uso para la demostración autenticada de E2.

Implemento credenciales BCrypt, JWT HS256 de 15 minutos y sesiones persistidas.
Verifico firma, emisor, audiencia, vigencia, sesión y usuario activo en Identidad.
Gateway, Reservas y Laboratorios consultan Identidad en cada petición protegida.
Conservo el diagnóstico e incorporo permisos mínimos de catálogo por rol;
la cuenta bootstrap no recibe un rol administrativo automáticamente.
Detallo su concesión explícita y alcance en
[catálogo ejecutable](laboratorios-e2.md). No presento todavía permisos
completos de todos los módulos. La validación académica interna, renovación y
cierre de sesión propia sí están implementados; las APIs académicas públicas no.

## Construcción y arranque

Desde la raíz, con JDK 25 o posterior compatible:

```sh
sh ./mvnw -B -ntp clean verify
```

En Windows uso `.\mvnw.cmd -B -ntp clean verify`.
Conservo el objetivo de compilación Java 25 y Spring Boot 3.5.16.
Arranco cada JAR en una terminal con sus variables previamente definidas:

```sh
java -jar src/servicio-identidad/target/servicio-identidad-0.0.1-SNAPSHOT.jar
java -jar src/servicio-laboratorios/target/servicio-laboratorios-0.0.1-SNAPSHOT.jar
java -jar src/servicio-reservas/target/servicio-reservas-0.0.1-SNAPSHOT.jar
java -jar gateway/target/gateway-0.0.1-SNAPSHOT.jar
```

No ejecuto esas cuatro órdenes secuencialmente en una única terminal.
Inicio primero las bases, después Identidad y Laboratorios, después Reservas,
y finalmente Gateway. Para contenedores defino `SERVER_ADDRESS=0.0.0.0`;
por defecto mantengo `127.0.0.1`. No publico las bases, Identidad ni los
servicios de negocio en interfaces públicas. Solo publico Gateway en loopback.

## Interfaces de despliegue

| Proceso | Puerto interno por defecto | Variable para cambiarlo | Salud |
|---|---|---|---|
| Gateway | 8080 | `GATEWAY_PORT` | `GET /health`: solo proceso |
| Identidad | 8083 | `IDENTIDAD_PORT` | `GET /health`: proceso y consulta SQL |
| Laboratorios | 8081 | `LABORATORIOS_PORT` | `GET /health`: proceso y tabla propia, perfil e2 |
| Reservas | 8082 | `RESERVAS_PORT` | `GET /health`: proceso y tabla propia, perfil e2 |

No uso `/api/reservas/comunicacion` como healthcheck de E2: quiero poder
observar un servicio Reservas vivo que responda 503 si Laboratorios falla.

| Variable | Procesos | Configuración |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Laboratorios, Reservas | `e2`, obligatorio para esta demostración |
| `SERVER_ADDRESS` | Los cuatro | Loopback local; `0.0.0.0` dentro de contenedores |
| `IDENTIDAD_URL` | Gateway, Laboratorios, Reservas | Local: `http://127.0.0.1:8083`; red Compose: `http://identidad:8083` |
| `LABORATORIOS_URL` | Gateway, Reservas | Local: `http://127.0.0.1:8081`; Compose: `http://laboratorios:8081` |
| `RESERVAS_URL` | Gateway | Local: `http://127.0.0.1:8082`; Compose: `http://reservas:8082` |
| `CLAB_INTERNAL_KEY` | Los cuatro | Mismo secreto aleatorio de al menos 32 caracteres; autentica consultas internas |
| `CLAB_JWT_SECRET_BASE64` | Solo Identidad | Base64 de al menos 32 bytes aleatorios; no usar una frase codificada |
| `CLAB_BOOTSTRAP_USER` | Identidad | Nombre de la cuenta local de diagnóstico |
| `CLAB_BOOTSTRAP_PASSWORD_HASH` | Identidad | Hash BCrypt de contraseña local; nunca la contraseña en texto plano |
| `IDENTIDAD_DB_URL`, `IDENTIDAD_DB_USER`, `IDENTIDAD_DB_PASSWORD` | Identidad | JDBC PostgreSQL y credenciales de su base |
| `LABORATORIOS_DB_URL`, `LABORATORIOS_DB_USER`, `LABORATORIOS_DB_PASSWORD` | Laboratorios | JDBC PostgreSQL y credenciales de su base |
| `RESERVAS_DB_URL`, `RESERVAS_DB_USER`, `RESERVAS_DB_PASSWORD` | Reservas | JDBC PostgreSQL y credenciales de su base |
| `GATEWAY_REQUESTS_PER_MINUTE` | Gateway | Entero positivo; 120 por defecto |

No cargo `.env` automáticamente al arrancar Java: exporto las variables en
cada terminal o las inyecto con Compose. Evito `set -x`, volcados del entorno
y capturas con valores sensibles. Mantengo secretos fuera del repositorio.

## Inicialización de las bases

Preparo tres bases PostgreSQL distintas y tres usuarios propietarios distintos:
`clab_identidad`, `clab_laboratorios`, `clab_reservas`. No concedo permisos sobre
bases ajenas. Para crear roles sin escribir contraseñas en scripts ni historial,
uso `createuser --pwprompt` y `createdb --owner` con una cuenta administrativa:

```sh
createuser --host HOST --username ADMIN --pwprompt clab_identidad_app
createdb --host HOST --username ADMIN --owner clab_identidad_app clab_identidad
createuser --host HOST --username ADMIN --pwprompt clab_laboratorios_app
createdb --host HOST --username ADMIN --owner clab_laboratorios_app clab_laboratorios
createuser --host HOST --username ADMIN --pwprompt clab_reservas_app
createdb --host HOST --username ADMIN --owner clab_reservas_app clab_reservas
```

Sustituyo `HOST` y `ADMIN` por los datos locales. Con instancias PostgreSQL
independientes puedo usar la inicialización de la imagen oficial, sin reutilizar
usuarios ni contraseñas entre servicios. En instancias compartidas también
restrinjo CONNECT y los privilegios de PUBLIC según la configuración de Calidad.

Configuro cada URL como `jdbc:postgresql://HOST:5432/NOMBRE_BASE`.
No añado claves foráneas entre bases.

Al iniciar Identidad ejecuto `src/servicio-identidad/src/main/resources/schema.sql`
mediante Spring SQL Init. Creo usuarios, sesiones, renovación y tablas
de roles y referencias académicas si no existen.
Inserto la cuenta bootstrap solo si no existe; no cambio su contraseña al
reiniciar. Laboratorios crea `clab_catalogo`; Reservas crea `clab_reserva`.
Reservas añade datos de negocio, exclusión, idempotencia, auditoría y cambio
local con una migración aditiva y cinco endpoints. Laboratorios incorpora
migración aditiva y cuatro operaciones de catálogo. Las referencias académicas,
roles y accesos requieren aprovisionamiento explícito según sus guías.
No presento esas operaciones como migración completa del legado.
Para reiniciar una prueba no borro volúmenes con datos que deba conservar.

Genero el hash de contraseña en una terminal interactiva después de compilar:

```sh
java -Dloader.main=com.clab.identidad.GenerarHash -cp src/servicio-identidad/target/servicio-identidad-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher
```

La utilidad pide la contraseña sin eco, exige al menos 12 caracteres y muestra
solo su hash. Lo guardo como secreto local en `CLAB_BOOTSTRAP_PASSWORD_HASH`.
Si Compose interpreta los signos `$` del hash, uso el mecanismo de valores
literales de la versión de Compose empleada; compruebo el resultado sin publicar
la salida de `docker compose config` con secretos resueltos.

Genero claves aleatorias localmente con `openssl rand -base64 32` para JWT y
`openssl rand -hex 32` para la clave interna. No publico sus salidas.

## Token y ruta protegida

Uso el usuario bootstrap y su contraseña local. Con Python 3 obtengo y uso
el token sin poner la contraseña en argumentos ni imprimirlo:

```sh
python3 - <<'PY'
import getpass, json, urllib.request
base = "http://127.0.0.1:8080"
body = json.dumps({"usuario": input("Usuario: "), "password": getpass.getpass()}).encode()
request = urllib.request.Request(base + "/api/v1/auth/token", body,
    {"Content-Type": "application/json"})
with urllib.request.urlopen(request, timeout=15) as response:
    token = json.load(response)["access_token"]
request = urllib.request.Request(base + "/api/v1/reservas/comunicacion",
    headers={"Authorization": "Bearer " + token})
with urllib.request.urlopen(request, timeout=20) as response:
    print(response.status, json.load(response))
PY
```

Sin token:

```sh
curl -i http://127.0.0.1:8080/api/v1/reservas/comunicacion
```

Espero 401 con `WWW-Authenticate: Bearer`. Con una sesión válida espero 200;
con Laboratorios detenido espero 503 y código `DEPENDENCIA_NO_DISPONIBLE`.
Si Identidad falla, también espero 503: no confundo indisponibilidad con
contraseña incorrecta. No muestro JWT ni contraseñas en capturas o videos.

## Rutas y correspondencia de despliegue

| Método y ruta externa | Destino | Alcance |
|---|---|---|
| `POST /api/v1/auth/token` | Identidad `/api/v1/auth/token` | RF-01/HU-01, autenticación mínima |
| `POST /api/v1/auth/renovaciones` | Identidad, misma ruta | Rotación de sesión |
| `DELETE /api/v1/auth/sesion` | Identidad, misma ruta | Cierre de sesión propia |
| `GET /api/v1/laboratorios/info` | Laboratorios `/api/laboratorios/info` | Diagnóstico protegido, soporte de RF-01/RF-02 |
| `GET /api/v1/reservas/comunicacion` | Reservas `/api/reservas/comunicacion` | Diagnóstico protegido con dependencia de Laboratorios |
| `GET /health` | Gateway local | Proceso, sin autenticación |
| `GET/POST /api/v1/laboratorios` | Laboratorios, misma ruta | Catálogo autorizado |
| `GET/PATCH /api/v1/laboratorios/{laboratorioId}` | Laboratorios, misma ruta | Metadatos, no cambio de estado |
| `GET/POST /api/v1/reservas` | Reservas, misma ruta | Consulta propia y confirmación |
| `GET /api/v1/reservas/{reservaId}` | Reservas, misma ruta | Consulta propia |
| `GET /api/v1/reservas/solicitudes` | Reservas, misma ruta | Resultado por clave propia |
| `GET /api/v1/disponibilidades` | Reservas, misma ruta | Catálogo y ocupación actual |

No relaciono estas rutas de diagnóstico con RF-03–RF-16 como si ya
implementaran sus funciones. El contrato actual está en `api/openapi.yaml`
y amplía la cobertura de diseño de E1 según
[contrato E2](contrato-e2.md). La tabla anterior solo contiene rutas externas
implementadas. Las dos interfaces internas de Identidad no se publican por
Gateway. Las otras 52 operaciones del contrato siguen diseñadas.

## Fallos, límites y seguridad pendiente

Uso conexión de 2 s y lectura de 2 s en Reservas → Laboratorios y en las
consultas de autorización de los servicios. En Gateway uso conexión de 2 s
y lectura de 5 s por llamada saliente. No sumo esos valores como SLA total:
pueden intervenir consultas secuenciales, DNS, espera de base y procesamiento.
No implemento reintentos ni circuit breaker en este incremento.

Limito globalmente por proceso a 120 peticiones `/api/` por ventana fija de
60 s, configurable, incluyendo login y peticiones rechazadas. Devuelvo
429 y `Retry-After: 60`; no limito `/health`. No presento esta cuota local
como protección distribuida ni como limitación por usuario.

HTTP sin TLS solo sirve para la prueba local aislada. No considero esta base
lista para producción: faltan permisos completos de todos los módulos,
límites específicos de login, circuit breaker, TLS y una estrategia de
migración concurrente entre réplicas. Identidad permite cerrar la sesión
propia; desactivación de usuarios y administración de roles requieren SQL local.

El 503 de diagnóstico no demuestra ausencia de escritura. La creación
fallida se comprueba por separado con H2 TCP y consultas de las cuatro tablas
de Reservas; PostgreSQL/Compose sigue pendiente para el incremento.

## Verificación de la base inicial 0.1.0

En la base inicial compilo con OpenJDK Temurin 27.0.1.1, objetivo Java 25, y ejecuto
`sh ./mvnw -B -ntp clean verify`: 14 pruebas correctas, sin fallos ni omisiones
(5 de Identidad, 6 de Gateway y 3 preexistentes de Reservas).

Compruebo OpenAPI con `openapi-spec-validator` y valido los cuerpos de nueve
respuestas de los cuatro procesos Java reales frente al contrato.
Uso tres bases H2 independientes en memoria como apoyo de prueba; no las
incluyo como dependencia de ejecución en los JAR publicados.
Observo 401 sin token, 401 con token inválido, emisión correcta, rechazo de
contraseña incorrecta, consultas autenticadas, 503 con Laboratorios detenido,
recuperación a 200 y 503 con Identidad detenida. También compruebo 401 al
acceder directamente a ambos servicios sin token en el perfil `e2`.
También ejecuto el script existente `scripts/verificar_esqueleto.py` sin
perfil E2: pasan consulta directa, comunicación, caída y recuperación del
modo E1 con dos JAR reales.

Compilo el documento acumulativo mediante pdfLaTeX, Biber y dos pasadas
adicionales de pdfLaTeX, sin errores, referencias indefinidas ni desbordes
registrados en la última pasada. No sustituyo el PDF grupal con esa salida
de comprobación ni afirmo una revisión visual.

Mi comprobación independiente con PostgreSQL y Compose sigue pendiente:
no tengo acceso al motor Docker en este entorno. Calidad registra en
ADR-005 y en el commit `5012727`, integrado en `30e4471`, su ejecución de
siete contenedores saludables, llamadas 401/200, caída y recuperación
503/200 y continuidad de sesión al recrear Identidad. Conservo esa procedencia
sin presentar el reporte ajeno como una ejecución propia.
Las pruebas anteriores no
acreditan confirmaciones de reservas, persistencia tras reiniciar procesos,
concurrencia ni los objetivos de rendimiento.

Para el incremento de catálogo 0.3.0 registro las nuevas comprobaciones en
[catálogo ejecutable](laboratorios-e2.md): 31 pruebas Maven y 28 llamadas
contra cuatro JAR y tres bases H2 TCP independientes. No sustituyo las
evidencias personales por esos resultados técnicos.

## Base documental

Conservo el estado propuesto de ADR-001 a ADR-003, sin atribuir aprobación
colectiva. Incorporo ADR-004 actualizado en `27da839`, que fija los límites
de 2 s de conexión y 2 s de lectura, un intento y 503 antes de registrar
la reserva si falla Laboratorios; la confirmación sigue pendiente de
implementación. Uso ADR-005 como interfaz de despliegue inicial;
la integración de nuevos contenedores requiere actualizar Compose y sus
healthchecks. La integración de Calidad ya está publicada en `30e4471`:
conservo Dockerfiles y Compose sin cambios en este bloque.
Los Dockerfiles actualizados incluyen los POM nuevos del reactor.
Para Gateway, el POM padre queda en `../pom.xml`; para Identidad, en
`../../pom.xml`. La raíz es el contexto de construcción.
Uso el README general y `.env.example` publicados por Calidad para el
arranque con Compose, sin sustituirlos con las instrucciones de ejecución
directa por JAR de esta guía.
