# Desarrollo — Ejecución, validación y demostración

## Estado actual y cierre de E2

El [cierre de Desarrollo](cierre-e2.md) reúne el alcance actual, las pruebas
por nivel, la demostración pendiente y las comprobaciones que corresponden
al equipo. Las [fuentes de estas secciones](fuentes-e2.md) distinguen respaldo
bibliográfico de evidencia de ejecución.

Documento la nueva base en [integración E2](integracion-e2.md): Gateway,
Identidad, perfil protegido `e2`, variables, bases independientes y rutas
de salud. El contrato grupal está en
[`api/openapi.yaml`](../../api/openapi.yaml).
En [contrato E2](contrato-e2.md) documento las dieciséis historias de E1,
sus operaciones, ejemplos y reglas REST. Distingo diseño de implementación:
las operaciones diseñadas no se registran automáticamente en Gateway.
Los incrementos de código sí incorporan las operaciones marcadas implementadas,
sin modificar la integración Docker publicada por Calidad.

En [catálogo ejecutable](laboratorios-e2.md) documento cuatro operaciones
de Laboratorios con persistencia, auditoría, roles mínimos y alcance por
laboratorio. No asigno privilegios administrativos al usuario bootstrap.
Conservo los puertos y variables de Compose; la concesión de roles es
administrativa y explícita hasta implementar su API.

En [Reservas persistentes](reservas-e2.md) documento confirmación, consultas,
disponibilidad e idempotencia, con validación académica interna por REST.
Distingo el alcance propio y el bloqueo global implementados de los alcances
administrativos, bloqueos y barreras todavía diseñados.

En [ciclo de sesión y resiliencia](seguridad-e2.md) documento renovación
opaca con rotación transaccional, cierre de sesión propia y límites de cada
llamada crítica. Las comprobaciones cubren componentes y cuatro JAR con H2;
no las presento como validación nueva de PostgreSQL/Compose.

Para estos incrementos utilizo OpenAI GPT-6.1 Sol en la preparación del código,
contrato, pruebas y documentación. Distingo las pruebas automatizadas de
la ejecución personal y de la validación de Compose por el equipo. No atribuyo
aprobación de Arquitectura a las decisiones que conservan estado propuesto.
Los resultados y límites de comprobación constan en la guía de integración.
Para el contrato uso validación OpenAPI, comprobación automatizada de ejemplos,
referencias y cobertura RF/HU; contrasto las rutas implementadas con la base
ejecutable. Para Reservas compruebo componentes y cuatro JAR con H2;
PostgreSQL/Compose, Java 25 exacto y evidencias personales siguen pendientes.

Complemento del [README de la raíz](../../README.md), que conserva los aportes
existentes. No cambia el runtime ni la implementación de los compañeros.

## Preparación y compilación

Requisitos: JDK 25, puertos disponibles y acceso a dependencias Maven durante la
primera compilación. El wrapper está incluido; no hace falta instalar Maven.
Desde la raíz del repositorio:

```powershell
java -version
.\mvnw.cmd clean verify
```

Linux/macOS:

```sh
java -version
sh ./mvnw clean verify
```

Se generan los JAR de Gateway, Identidad, Laboratorios y Reservas.
La base actual tiene 56 pruebas Maven. Las tres pruebas originales de
`ReservasControllerTest` usan una dependencia simulada; no se confunden con
las pruebas de cuatro procesos reales. El estado contractual sigue en 0.5.0:
este cierre documental no añade endpoints ni cambia su comportamiento.

Después de instalar las dependencias de `scripts/requirements-openapi.txt`,
ejecutar desde la raíz:

```sh
python scripts/validar_openapi.py
python scripts/validar_documentacion_desarrollo.py
```

El segundo script contrasta las 69 filas del inventario y los 16 índices
RF/HU con OpenAPI, además de las claves citadas por las secciones propias.
No comprueba DOI, funcionamiento del sistema ni cumplimiento grupal.

## Regresión histórica E1: tres terminales, no demostración autenticada E2

Los pasos siguientes son exclusivamente el modo E1 sin perfil `e2`.
Para E2 usar [integración](integracion-e2.md) y [cierre](cierre-e2.md):
cuatro aplicaciones, bases independientes, autenticación y Gateway.

Terminal A, desde la raíz:

```sh
java -jar src/servicio-laboratorios/target/servicio-laboratorios-0.0.1-SNAPSHOT.jar
```

Terminal B:

```sh
java -jar src/servicio-reservas/target/servicio-reservas-0.0.1-SNAPSHOT.jar
```

Terminal C, PowerShell:

```powershell
whoami
hostname
Get-Date -Format o
Invoke-RestMethod http://127.0.0.1:8081/api/laboratorios/info | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8082/api/reservas/comunicacion | ConvertTo-Json -Depth 3
```

En Linux/macOS, las consultas equivalentes son:

```sh
whoami
hostname
date -Iseconds
curl -i http://127.0.0.1:8081/api/laboratorios/info
curl -i http://127.0.0.1:8082/api/reservas/comunicacion
```

Con los dos procesos activos, ambas consultas deben responder 200 y la segunda
incluye el mensaje de Laboratorios. Detener **solo Laboratorios** con Ctrl+C en
A. Repetir la consulta a Reservas: debe responder 503; el proceso de Reservas
sigue vivo. Reiniciar Laboratorios y repetir: debe recuperarse a 200 sin
reiniciar Reservas. No se crea ninguna reserva ni se escribe una base de datos.

PowerShell puede lanzar una excepción con el 503. Para ver el estado con una
salida equivalente a Linux, usar `curl.exe -i` (no el alias `curl` de versiones
antiguas de PowerShell):

```powershell
curl.exe -i http://127.0.0.1:8082/api/reservas/comunicacion
```

## Configuración del diagnóstico E1

| Variable | Valor predeterminado | Consideración |
|---|---|---|
| `LABORATORIOS_PORT` | `8081` | Cambiar también la URL que usa Reservas si se modifica este puerto. |
| `RESERVAS_PORT` | `8082` | Puerto HTTP de Reservas. |
| `LABORATORIOS_URL` | `http://127.0.0.1:8081` | URL base; no añadir `/api/laboratorios/info` porque el cliente añade la ruta. |
| `SERVER_ADDRESS` | `127.0.0.1` | No exponer en una red pública el esqueleto sin autenticación. |

Por ejemplo, antes de arrancar los procesos, si se usa 9081 para Laboratorios:

```powershell
$env:LABORATORIOS_PORT = '9081'
$env:LABORATORIOS_URL = 'http://127.0.0.1:9081'
```

Definir cada variable en la terminal del proceso que la necesita. En Linux/macOS
se usa `export LABORATORIOS_PORT=9081` y
`export LABORATORIOS_URL=http://127.0.0.1:9081`.

## Regresión automatizada E1 con dos procesos reales

Requisito adicional opcional: Python 3, sin paquetes externos. Después de compilar:

```powershell
python scripts/verificar_esqueleto.py --salida verificacion-local.json
```

En Linux/macOS usar `python3`. Si Python o Java no están en PATH, invocar el
ejecutable correspondiente; `--java` permite seleccionar la ruta del JDK 25.
El script escoge puertos locales libres, inicia sus propios dos JAR, comprueba
consulta directa, comunicación anidada, caída y recuperación; finalmente detiene
solo sus procesos. No compila ni modifica código ni detiene servicios ajenos.
Una carrera al asignar puertos puede hacer fallar el arranque: revisar logs y
reintentar, no atribuir ese fallo a una confirmación del comportamiento esperado.

El resultado JSON registra estados HTTP, versión Java, fechas UTC y SHA-256 de
los JAR; los logs quedan en un directorio temporal indicado al terminar. El
script no sobrescribe un resultado existente. `verificacion-local.json` es
salida local: no subir automáticamente logs, `target/`, credenciales o archivos
del entorno. Revisar el resultado antes de incorporarlo como evidencia propia.

El [resultado asistido](verificacion-asistida.json) corresponde a la ejecución
automatizada del asistente descrita en [su alcance](verificacion.md); **no
acredita ejecución personal del integrante ni participación en el video**.

## Diagnóstico breve

- `release version 25 not supported`: seleccionar JDK 25 y comprobar JAVA_HOME.
- Puerto ocupado: detener solo el proceso propio o cambiar puerto y URL de forma
  coherente. No finalizar procesos ajenos indiscriminadamente.
- 503 con ambos procesos: consultar directamente Laboratorios, revisar URL,
  puertos y logs; no asumir que el endpoint creó o rechazó una reserva.
- Descarga Maven fallida: revisar conectividad y repetir `clean verify`; no
  presentar una compilación interrumpida como correcta.

## Video y seguimiento

El guion E1 siguiente es histórico, no la grabación final de E2. Para el
segmento E2 usar el guion del [cierre](cierre-e2.md). Mostrar rostro y rol; explicar los
dos procesos y REST/JSON; mostrar arranque y petición anidada; detener la
dependencia, observar 503, recuperarla y observar 200; cerrar con los límites de
E1. El miembro debe ejecutar y explicar su demostración, no atribuirse la prueba
del asistente. Coordinar duración con el video del equipo y no mostrar secretos.

En [#3](https://github.com/Danxxx777/clab-pfc-7a/issues/3), enlazar los aportes
publicados y la ejecución personal cuando exista. El [plan](plan-entregas.md)
incluye las tareas que se deben trasladar a un Project real; los resultados de
PE-U1, su contraste y el enlace del tablero siguen requiriendo incorporación.

Preparado con asistencia de OpenAI GPT-6.1 Sol. El código base y las tres pruebas
previas conservan la procedencia declarada en el README raíz y la bitácora.
