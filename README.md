# CLAB - Proyecto Fin de Curso

Gestión de laboratorios y reservas de la UTEQ. Repositorio acumulativo de Aplicaciones Distribuidas, con código, documentación, actividades individuales y evidencias.

## Accesos a las entregas

- **GA-TL-03 SUM - OpenAPI 3:** [índice por estudiante](actividades/GA-TL-03/README.md). [Entrega individual de Byron Daniel Loor Mendoza](docs/api/Byron-Daniel-Loor-Mendoza/README.md).
- **PFC E1:** [informe PDF](docs/main.pdf), [fuente principal LaTeX](docs/main.tex) y [video](https://youtu.be/whyKD8NsjFg).
- **PFC E2:** [secciones de la entrega](docs/e2/) y [arquitectura de componentes de Reservas](docs/diagramas/c4-componentes-reservas-e2.md). El informe acumulativo usa `docs/main.tex`.
- **Arquitectura:** [diagramas](docs/diagramas/) y [decisiones ADR](docs/adr/).
- **Código:** [Laboratorios](src/servicio-laboratorios/), [Reservas](src/servicio-reservas/) y [Gateway](gateway/).
- **Seguimiento:** [evidencias](evidencias/) y [bitácora](BITACORA.md).

### Video de presentación E2

https://www.youtube.com/watch?v=Eh-KuQFur7M

## Estructura del proyecto

```text
clab-pfc-7a/
  src/             Servicios Java de Laboratorios y Reservas
  gateway/         Preparación del API Gateway
  docs/            Informe acumulativo, arquitectura y documentación
    api/           Entregas individuales de GA-TL-03, una carpeta por estudiante
    e2/            Secciones de la segunda entrega del PFC
    adr/           Decisiones de arquitectura
    diagramas/     Fuentes de los diagramas
  actividades/     Índices de talleres y actividades
  evidencias/      Evidencias generales y antecedentes del PFC
  api/             Contrato inicial de E2, todavía sin operaciones
  scripts/         Herramientas de apoyo del proyecto
  .mvn/            Configuración del Maven Wrapper
  pom.xml          Proyecto Maven y sus módulos
  docker-compose.yml
  README.md
  BITACORA.md
```

Las evidencias específicas de GA-TL-03 se conservan dentro de la carpeta de cada estudiante en `docs/api/`. Los archivos `mvnw`, `mvnw.cmd`, `.env.example` y la configuración de Docker permanecen en la raíz para ejecutar los comandos documentados.

## Documentación y uso

Despliega el apartado que necesites.

<details>
<summary>GA-TL-03 SUM - Entregables individuales y rutas</summary>

Cada integrante presenta su propia carpeta dentro de este repositorio, conforme a la aclaración del docente.

- **Byron Daniel Loor Mendoza:** [carpeta individual](docs/api/Byron-Daniel-Loor-Mendoza/README.md), ubicada en `docs/api/Byron-Daniel-Loor-Mendoza/`.
  - [Contrato OpenAPI](docs/api/Byron-Daniel-Loor-Mendoza/openapi.yaml), [colección](docs/api/Byron-Daniel-Loor-Mendoza/clab.postman_collection.json) y [entorno de Postman](docs/api/Byron-Daniel-Loor-Mendoza/clab.postman_environment.json).
  - [Informe de diseño](docs/api/Byron-Daniel-Loor-Mendoza/diseno-api.pdf) y [fuente LaTeX](docs/api/Byron-Daniel-Loor-Mendoza/diseno-api.tex).
  - [Validación de Swagger](docs/api/Byron-Daniel-Loor-Mendoza/evidencias/validacion-swagger.png) y [revisión en Postman](docs/api/Byron-Daniel-Loor-Mendoza/evidencias/postman/).
  - [PDF de una página para el SGA](docs/api/Byron-Daniel-Loor-Mendoza/sga.pdf).

Los ejemplos de Postman corresponden al diseño del contrato, no a peticiones ejecutadas contra el servicio.

[Índice de GA-TL-03](actividades/GA-TL-03/README.md). Las demás secciones mantienen la documentación acumulativa del PFC y sus otras actividades.

</details>

<details>
<summary>PFC E1 - Contexto, equipo, antecedentes e informe</summary>

CLAB es la aplicación web de gestión de laboratorios y reservas desarrollada en semestres anteriores, con un backend centralizado. El PFC de Aplicaciones Distribuidas propone evolucionarla hacia una arquitectura distribuida. Esta base para E1 contiene dos servicios Java mínimos que intercambian información mediante HTTP y JSON; ese esqueleto no equivale a la migración del sistema de negocio.

### Integrantes y responsabilidades de E1

- Byron Daniel Loor Mendoza, Responsable de Documentación. [Seguimiento del bloque](https://github.com/Danxxx777/clab-pfc-7a/issues/1).
- Roger Garcia (`Esteiben`), Líder de Desarrollo. [Comunicación, esqueleto y plan técnico](https://github.com/Danxxx777/clab-pfc-7a/issues/3).
- Juliana Emanuel Pino (`JulianaEmanuel`), Arquitecta. [Arquitectura y ADR-001](https://github.com/Danxxx777/clab-pfc-7a/issues/2).
- Carlos Manotoa (`CarlosManotoa007`), Responsable de Calidad. [Calidad y evidencias](https://github.com/Danxxx777/clab-pfc-7a/issues/4).

Las issues se abrieron el 21 de noviembre de 2026 para vincular los aportes
existentes y seguir los pendientes reales de cada bloque.

El borrador del informe reúne las declaraciones de Carlos y Byron y los
registros de asistencia presentes en los archivos de Arquitectura y Desarrollo.
En el registro de CAP/PACELC queda por confirmar la versión concreta del modelo
y la revisión personal de su responsable.

### Organización

```text
clab-pfc-7a/
  src/
    servicio-laboratorios/      Servicio que responde la consulta
    servicio-reservas/          Servicio que consulta a Laboratorios
  docs/
    adr/                        Registros de decisiones de arquitectura
    diagramas/                  Diagramas editables
  evidencias/                   Evidencias reales obtenidas por el equipo
  BITACORA.md                   Registro del trabajo realizado
  pom.xml                       Proyecto Maven con los dos servicios de E1
  mvnw
  mvnw.cmd
```

El código de semestres anteriores se consulta en [Clab--Sistema](https://github.com/Danxxx777/Clab--Sistema). Esta copia conserva el trabajo del equipo de PFC desde noviembre de 2026; el código heredado se retiró de sus archivos y del historial de `main`. Se mantiene la procedencia del proyecto.

El [informe original de CLAB](evidencias/antecedentes/CLAB-informe-original-2026.pdf)
se conserva como antecedente documental. Sus páginas 14 y 15 contienen los
dieciséis requisitos de origen, las páginas 19 y 20 describen el diagnóstico
y las páginas 45 a 47 incluyen la guía de entrevistas y una fotografía.
Las historias de E1 remiten a esos requisitos. El acta firmada o el audio
consentido que exige la guía vigente siguen pendientes de incorporación.

Abre la raíz del repositorio en el editor. En IntelliJ IDEA, importa el `pom.xml` de la raíz como proyecto Maven. Este archivo incluye los dos módulos de `/src/`.

### Compilación del documento de E1

El archivo principal es `docs/main.tex`. Se compila con pdfLaTeX y Biber
desde la carpeta `docs`. El resultado es `docs/main.pdf`.

```powershell
Set-Location docs
pdflatex -interaction=nonstopmode -halt-on-error main.tex
biber main
pdflatex -interaction=nonstopmode -halt-on-error main.tex
pdflatex -interaction=nonstopmode -halt-on-error main.tex
```

El informe utiliza la clase `article`, en una columna compacta, conserva la
portada académica y coloca las figuras y tablas dentro de su sección.
La distribución TeX debe incluir `fontenc`, `geometry`, `babel` con español, `csquotes`,
`graphicx`, `float`, `array`, `microtype`, `enumitem`, las fuentes Times y Courier de `psnfss`, `biblatex` con el estilo
`ieee`, `xurl` e `hyperref`. Las bibliografías son `docs/referencias.bib` y
`docs/arquitectura/fuentes-arquitectura.bib`. Las figuras C4 se incluyen desde
`docs/figuras` y las capturas desde `evidencias`.

El informe integra los aportes disponibles de arquitectura, requisitos y
calidad, la tabla de aportes y las capturas. La aprobación de las propuestas
y la integración de los apartados restantes de E1 siguen pendientes.

</details>

<details>
<summary>Servicios Java - Requisitos, compilación, arranque y comprobaciones</summary>

### Requisitos de ejecución

- JDK 25 con `java` disponible en la terminal. Compruébalo con `java -version`.
- Acceso a Internet durante la primera compilación para descargar Maven y sus dependencias.
- Puertos locales 8081 y 8082 disponibles.

El Maven Wrapper incluido permite compilar desde Windows, Linux y macOS. El proyecto utiliza Spring Boot 3.5.16 y Java 25.

### Compilación

Desde la raíz del repositorio, en PowerShell ejecuta

```powershell
.\mvnw.cmd clean verify
```

En Linux o macOS usa `sh ./mvnw clean verify`.

El proceso compila los dos servicios, ejecuta las pruebas automatizadas de la consulta HTTP y genera un JAR ejecutable por servicio. Las pruebas usan una respuesta simulada de Laboratorios para comprobar la conversión de JSON y el tratamiento de conexión fallida o respuesta vacía.

### Arranque de los servicios

Abre dos terminales situadas en la raíz del repositorio.

En la primera ejecuta Laboratorios

```powershell
java -jar src/servicio-laboratorios/target/servicio-laboratorios-0.0.1-SNAPSHOT.jar
```

En la segunda ejecuta Reservas

```powershell
java -jar src/servicio-reservas/target/servicio-reservas-0.0.1-SNAPSHOT.jar
```

Ambos servicios se enlazan a `127.0.0.1`. La URL de Laboratorios que utiliza Reservas se configura con `LABORATORIOS_URL`. Los puertos pueden configurarse con `LABORATORIOS_PORT` y `RESERVAS_PORT`. Si cambias el puerto de Laboratorios, ajusta también `LABORATORIOS_URL` antes de iniciar Reservas.

### Consulta entre servicios

Desde una tercera terminal en PowerShell ejecuta

```powershell
Invoke-RestMethod http://127.0.0.1:8081/api/laboratorios/info | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8082/api/reservas/comunicacion | ConvertTo-Json -Depth 3
```

La segunda petición llega a Reservas. Ese servicio consulta a Laboratorios por HTTP, espera su respuesta y la incluye en el JSON que entrega al cliente. El resultado esperado es

```json
{
  "servicio": "reservas",
  "laboratorios": {
    "servicio": "laboratorios",
    "mensaje": "Servicio de laboratorios de CLAB disponible"
  }
}
```

La llamada es sincrónica y utiliza REST con JSON. Reservas tiene límites de conexión y lectura de dos segundos cada uno. Si Laboratorios está detenido, devuelve un error o entrega una respuesta vacía, Reservas responde HTTP 503. El endpoint realiza una consulta de comprobación de comunicación. Las operaciones de reserva y la persistencia se incorporarán al desarrollar la funcionalidad del PFC.

### Ejecución y evidencias del equipo

Para comprobar la dependencia entre procesos, ejecuta la consulta a Reservas, detén Laboratorios con `Ctrl+C`, repite la consulta y vuelve a iniciar Laboratorios. Repite la petición para observar la recuperación. Conserva los resultados que obtengas en tu ejecución.

Para mostrar tu usuario, equipo, fecha y hora en las capturas de terminal ejecuta

```powershell
whoami
hostname
Get-Date -Format o
```

Las capturas de ejecución, el video y la bitácora se elaboran a partir de las sesiones realizadas por los integrantes.

### Video de E1

[Ver presentación y demostración de CLAB] https://youtu.be/whyKD8NsjFg

</details>

<details>
<summary>PFC E2 - Preparación y ejecución con Docker Compose</summary>

Continuamos E2 en este repositorio, conservando el código, el documento,
las referencias, los ADR y las evidencias de E1. El documento acumulativo
sigue siendo docs/main.tex e incorpora docs/e2/index.tex.

docs/e2/ integra la estructura de E2, el C4 de componentes, los aportes
recibidos, un registro de cambios con fuentes y la matriz de las 16 historias
de E1. Los límites de los servicios conservan el estado propuesto de ADR-001.
El contrato grupal `api/openapi.yaml`, versión 0.5.0, cubre el diseño de los
16 requisitos: 69 operaciones, de las cuales 17 están implementadas y 52
permanecen diseñadas. La matriz distingue esa cobertura de la implementación.
Los contratos individuales de GA-TL-03 se conservan como antecedentes.
La validación estática se ejecuta con `python scripts/validar_openapi.py`,
con las dependencias de `scripts/requirements-openapi.txt`.

ADR-003 registra la descomposición como borrador para revisión. ADR-004 fija 2 segundos de conexión y 2 de lectura, un intento y HTTP 503
ante el fallo del catálogo, sin establecer un límite total de la petición.
ADR-005 documenta los cuatro servicios y tres bases PostgreSQL en Compose.
Las declaraciones de E1 se conservan; la sección de E2 contiene los textos
recibidos de Arquitectura, sin sustituir las declaraciones de los demás.

### PDF identificativo de E2 para el SGA

Fuente: `docs/sga-e2.tex`. Compilar desde `docs/`:

```powershell
pdflatex -interaction=nonstopmode -halt-on-error sga-e2.tex
```

La página identificativa enlaza el repositorio acumulativo. El documento
técnico acumulativo se compila por separado desde `docs/main.tex`.

### Levantar y comprobar el incremento de E2 con Docker Compose

Usa Docker Engine activo y Compose v2 o posterior. Desde la raíz, crea el
archivo local de configuración. Si ya tienes un .env para E2, conserva
sus valores para seguir usando los mismos volúmenes.

```fish
cp -n .env.example .env
chmod 600 .env
docker build -f src/servicio-identidad/Dockerfile -t clab-e2-identidad .
docker run --rm -it --entrypoint java clab-e2-identidad \
    -Dloader.main=com.clab.identidad.GenerarHash -cp app.jar \
    org.springframework.boot.loader.launch.PropertiesLauncher
```

Completa .env en un editor local. Define tres contraseñas distintas para
las bases, una clave interna aleatoria (32 caracteres como mínimo),
un secreto JWT generado con `openssl rand -base64 32` y el nombre de
usuario de prueba. Coloca el hash BCrypt generado entre comillas simples.
Haz esta preparación fuera de la grabación de evidencias. Identidad crea
la cuenta al iniciar por primera vez. El hash de una cuenta ya creada
no se actualiza al editar .env. PostgreSQL también aplica sus variables
de inicialización al crear el volumen por primera vez.

```fish
docker compose config --quiet
and docker compose up --build --wait --wait-timeout 180
and docker compose ps
```

El Gateway escucha en `127.0.0.1:8080` por defecto. Si ese puerto ya está
ocupado, cambia `CLAB_GATEWAY_HOST_PORT` y usa el nuevo puerto en las
solicitudes. El [procedimiento de Desarrollo](docs/desarrollo/integracion-e2.md#token-y-ruta-protegida)
permite solicitar un token y hacer la consulta protegida sin imprimirlo.

Para la aceptación, valida `api/openapi.yaml` y comprueba
`GET /api/v1/reservas/comunicacion` con token (200) y sin token (401).
Con Laboratorios detenido, repite la llamada autenticada y comprueba el
503 documentado. Restaura Laboratorios y repite la llamada para comprobar
la recuperación.

```fish
docker compose stop laboratorios
# Tras comprobar el 503:
docker compose start --wait --wait-timeout 120 laboratorios
# Tras comprobar la recuperación:
docker compose down
```

El desmontaje conserva los volúmenes de las tres bases. El diagnóstico
protegido verifica autenticación y comunicación. El contrato 0.5.0 registra
`POST /api/v1/reservas` como implementado y expuesto por el Gateway.
[Desarrollo documenta su prueba con H2](docs/desarrollo/reservas-e2.md).
La comprobación de Calidad en Compose cubre el diagnóstico y el ciclo de sesión.
La confirmación en PostgreSQL y Compose requiere su propia evidencia.

### Evidencias y bibliografía integradas

Las cuatro capturas de Calidad están en `evidencias/capturas/` y se incluyen
con sus resultados y procedencia en `docs/e2/12_prueba.tex`: siete contenedores
saludables, validación OpenAPI, diagnóstico autenticado HTTP 200 y rechazo
sin token HTTP 401. El registro también informa HTTP 503 ante el fallo de
Laboratorios, recuperación HTTP 200 y persistencia de sesión al recrear Identidad.
El diagnóstico no acredita la creación de reservas.

Las cuatro fuentes nuevas están citadas; el documento conserva 21 referencias,
incluidas las tres fuentes fundamentales de CAP/PACELC de E1.
La tabla identifica los aportes de Roger (`c541d2c`) y Calidad (`5012727`, `8da46d4`).

### Video y pendientes de E2

El [video de presentación de E2](https://www.youtube.com/watch?v=Eh-KuQFur7M) está disponible en YouTube. El seguimiento de Calidad está en el [issue #12](https://github.com/Danxxx777/clab-pfc-7a/issues/12), abierto. También faltan la acreditación de
FORM-TL-02 de CLAB, revisar la aprobación del diseño grupal y completar su implementación,
las evidencias personales y de sesiones de E2 exigidas (las fotos conservadas son de noviembre), los issues de E2 y el cierre
de las declaraciones de cada integrante. El registro de cambios requiere
las observaciones descartadas y sus motivos comunicados por el equipo.
Esta integración no constituye la entrega terminada.

</details>

<details>
<summary>Registro de asistencia de IA de E1</summary>

La reorganización en `legado/`, el esqueleto Java, sus pruebas automatizadas y estas instrucciones se prepararon con asistencia de OpenAI Codex. El asistente compiló los servicios y ejecutó las tres pruebas automatizadas con respuestas simuladas. Las evidencias de ejecución personal se obtienen en las sesiones de los integrantes.

</details>

<details>
<summary>Repositorios y procedencia</summary>

Repositorio acumulativo del PFC:
https://github.com/Danxxx777/clab-pfc-7a

Repositorio adicional de E2:
https://github.com/Danxxx777/TA-PFC-E2-PFC-Entrega-2

El repositorio acumulativo conserva E1 y añade E2, conforme a la guía.
El repositorio adicional contiene una copia de respaldo de E2 y no sustituye
la entrega acumulativa. Los avances se publican en ambos repositorios para
mantener el respaldo actualizado. La trazabilidad conserva sus relaciones
propuestas hasta la aprobación del contrato grupal.

</details>
