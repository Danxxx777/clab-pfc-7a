# GA-TL-03 SUM - Byron Daniel Loor Mendoza

Taller individual de diseño y documentación del API REST con OpenAPI 3. Servicio principal: Reservas y Agenda de CLAB. Toda mi entrega de esta actividad se reúne en `docs/api/Byron-Daniel-Loor-Mendoza/`, dentro del repositorio del PFC.

## Archivos de entrega

- [openapi.yaml](openapi.yaml): contrato OpenAPI 3.0.3 con cinco operaciones.
- [Colección de Postman](clab.postman_collection.json): solicitudes y 42 ejemplos de respuestas coincidentes con el contrato.
- [Entorno de Postman](clab.postman_environment.json): `baseUrl`, `token`, `idReserva` y `claveCreacion`.
- [Informe LaTeX](diseno-api.tex) y [PDF de dos páginas](diseno-api.pdf): diseño, trazabilidad, aportes y apartado de declaración personal.
- [Fuente del documento del SGA](sga.tex) y [PDF de una página](sga.pdf).
- [Captura de Swagger con fecha y hora](evidencias/validacion-swagger.png).
- [Capturas de revisión documental en Postman](evidencias/postman/).

## Operaciones del contrato

- `GET /api/v1/reservas`: listado paginado de reservas autorizadas.
- `POST /api/v1/reservas`: creación con control de reintentos mediante `Idempotency-Key`.
- `GET /api/v1/reservas/{idReserva}`: consulta por identificador.
- `PATCH /api/v1/reservas/{idReserva}`: cancelación con motivo e historial.
- `GET /api/v1/disponibilidades`: consulta de una franja y alternativas.

El listado admite `pagina` y `tamano`. Todas las operaciones utilizan Bearer JWT y un formato común de error. El C4 de componentes está en `docs/diagramas/c4-componentes-reservas-e2.md`, desde la raíz del repositorio. Las historias de E1 en `docs/Byron.tex` conservan los requisitos de origen, especialmente RF-04/HU-04, RF-05/HU-05 y RF-06/HU-06.

## Uso de Postman

Importar colección y entorno y seleccionar `CLAB - Local`. Configurar `baseUrl` sin barra final y un `token` válido para una ejecución posterior. El archivo entregado mantiene el token vacío. La variable `idReserva` identifica el recurso consultado o cancelado. `claveCreacion` es un UUID por intención de creación: conservarlo con el mismo cuerpo para reintentar y cambiarlo al iniciar una reserva distinta. La retención contractual de la clave es de 24 horas.

La revisión del 3 de diciembre de 2026 comprende importación, ejemplos guardados, variables, autenticación y exportación. Las capturas no representan peticiones ejecutadas contra un servicio implementado. Los GET no llevan cuerpo; POST y PATCH reciben JSON.

## Evidencias e historial

La captura original de Swagger conserva la fecha y hora del sistema. Las diez capturas de Postman se guardan sin alteración en `evidencias/postman/` de esta carpeta.

Se conserva el historial original del repositorio del taller: `6b273ad` y `b2749da`, del 1 de diciembre de 2026; `7370253`, del 2 de diciembre de 2026. El [PR #5](https://github.com/Danxxx777/clab-pfc-7a/pull/5) integró esos commits y el avance `37fc46d` en `main`, sin reescribir autores ni fechas. Los archivos de esta carpeta corresponden a la entrega individual de Byron Daniel Loor Mendoza.

## Compilación

Desde esta carpeta:

```powershell
xelatex -interaction=nonstopmode -halt-on-error diseno-api.tex
xelatex -interaction=nonstopmode -halt-on-error diseno-api.tex
xelatex -interaction=nonstopmode -halt-on-error sga.tex
```

También se pueden subir las fuentes LaTeX a Overleaf y seleccionar XeLaTeX. Las fuentes usan Arial Narrow y Consolas cuando están disponibles, con alternativas tipográficas si faltan.

## SGA y retroalimentación

El SGA recibe únicamente `sga.pdf`, de una página, con mis datos, la URL completa del repositorio en una sola línea y la ruta de mi carpeta individual. No se entrega el informe de diseño como archivo del SGA.

Después de publicar el cierre de esta actividad, se comprueba que los enlaces estén accesibles en `main`. El issue de retroalimentación del docente se atiende indicando los cambios realizados, antes de implementar el contrato en la actividad posterior.
