# GA-TL-03 SUM - CLAB

Taller individual de diseño y documentación del API REST con OpenAPI 3.

## Entregables

- [Contrato OpenAPI 3.0.3](../../docs/api/openapi.yaml).
- [Colección de Postman](../../docs/api/clab.postman_collection.json).
- [Entorno de Postman](../../docs/api/clab.postman_environment.json).
- [Informe de diseño](../../docs/diseno-api.tex) y [PDF](../../docs/diseno-api.pdf).
- [Documento del SGA](../../docs/sga.tex) y [PDF de una página](../../docs/sga.pdf).

Los archivos del contrato y de Postman se ubican en `/docs/api/`, como exige la guía. Esta carpeta reúne los accesos a los entregables sin duplicarlos. El API de negocio se implementa posteriormente; los ejemplos no acreditan ejecución del servicio.

## Contrato y trazabilidad

El servicio principal es Reservas y Agenda, según el C4 de componentes de `docs/diagramas/c4-componentes-reservas-e2.md`. Las historias HU-04, HU-05 y HU-06 de `docs/Byron.tex`, con sus RF de origen, sustentan las operaciones. El contrato documenta autenticación y permisos, disponibilidad y alternativas, creación con control de reintentos, consulta y cancelación con motivo.

## Postman

Importar colección y entorno y seleccionar `CLAB - Local`. Configurar `baseUrl`, sin barra final, y un `token` válido del servicio de Identidad. `idReserva` identifica el recurso consultado o cancelado. `claveCreacion` es un UUID por intención de creación: conservarlo con el mismo cuerpo para reintentar y cambiarlo al iniciar una reserva distinta. La retención contractual de la clave es de 24 horas.

Las rutas de negocio no están implementadas en el esqueleto de E1. Las respuestas guardadas son ejemplos del contrato. Los GET usan parámetros de consulta o de ruta y no llevan cuerpo. Solo POST y PATCH reciben JSON. No guardar tokens reales en Git.

## Historial de origen

El historial procede de [GA-TL-03-SUM](https://github.com/Danxxx777/GA-TL-03-SUM-Taller-de-dise-o-y-documentaci-n-del-API-REST-con-OpenAPI-3). La integración conserva los commits originales y sus fechas; no reescribe su autoría ni sus identificadores:

- `6b273ad`: creación del repositorio, 1 de diciembre de 2026.
- `b2749da`: base del contrato y colección, 1 de diciembre de 2026.
- `7370253`: exclusiones de temporales LaTeX, 2 de diciembre de 2026.

Los cambios posteriores pertenecen al commit de integración cuando se registre; no forman parte retrospectivamente de los commits anteriores. El historial se consulta con `git log --graph --oneline --all`.

## Compilación

Desde `/docs/`, con XeLaTeX y la fuente Arial Narrow:

```powershell
xelatex -interaction=nonstopmode -halt-on-error diseno-api.tex
xelatex -interaction=nonstopmode -halt-on-error diseno-api.tex
xelatex -interaction=nonstopmode -halt-on-error sga.tex
```

## Cierre de entrega

La carga y revisión personal del contrato en Swagger Editor quedó registrada en `evidencias/validacion-swagger.png`, con fecha y hora visibles del 3 de diciembre de 2026. Las capturas originales de la revisión en Postman se conservan en `evidencias/postman/`. La colección y el entorno se exportaron desde Postman y se comprobaron frente al contrato. Estas capturas muestran documentación y ejemplos guardados; no acreditan ejecución de un servicio implementado.

Falta la declaración personal de uso de IA. Después de incorporarla se recompila y se revisa el PDF del informe, que debe ocupar entre una y dos páginas. El SGA recibe solamente `docs/sga.pdf`, de una página, con la URL completa del repositorio.

Debe cotejarse el diseño con la retroalimentación de FORM-TL-02; no se ha recibido una confirmación de esa revisión. La implementación y sus pruebas pertenecen a la actividad posterior.

El cierre es el 5 de diciembre de 2026 a las 23:59, hora de Ecuador. Los commits y el push los realizo personalmente. La retroalimentación posterior se atiende mediante el issue del docente, indicando los cambios aplicados.

## Integración al PFC

La rama de trabajo es `ga-tl03-integracion`, basada en la versión `96f6598` del PFC. La fusión con el historial del taller está iniciada y pendiente del commit personal de integración. Antes de confirmarla, incorporar la declaración, recompilar el informe y preparar de nuevo los archivos modificados.

Después de revisar y confirmar personalmente la integración, publicar esta rama y unirla a `main` mediante una fusión normal. No utilizar squash ni rebase para esa unión, porque se necesita conservar los commits originales como parte del historial de `main`. Hasta completar esa unión, la entrega no está publicada en la rama principal del PFC.
