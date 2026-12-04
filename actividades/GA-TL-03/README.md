# GA-TL-03 SUM - CLAB

Taller individual de diseño y documentación del API REST con OpenAPI 3.

## Entregables

- [Contrato OpenAPI 3.0.3](../../docs/api/openapi.yaml).
- [Colección de Postman](../../docs/api/clab.postman_collection.json).
- [Entorno de Postman](../../docs/api/clab.postman_environment.json).
- [Informe de diseño](../../docs/diseno-api.tex) y [PDF](../../docs/diseno-api.pdf).
- [Captura de validación con fecha y hora](../../evidencias/validacion-swagger-revision-final.jpg).
- [Documento del SGA](../../docs/sga.tex) y [PDF de una página](../../docs/sga.pdf).

Los archivos del contrato y de Postman se ubican en `/docs/api/`, como exige la guía. Esta carpeta reúne los accesos a los entregables sin duplicarlos. El API de negocio se implementa posteriormente; los ejemplos no acreditan ejecución del servicio.

## Contrato y trazabilidad

El servicio principal es Reservas y Agenda, según el C4 de componentes de `docs/diagramas/c4-componentes-reservas-e2.md`. La [matriz de trazabilidad](../../docs/api/matriz-reservas-agenda.md) vincula cada operación con su requisito, su historia y un caso de verificación. El contrato documenta autenticación y permisos, disponibilidad y alternativas, creación con control de reintentos, consulta y cancelación con motivo.

## Postman

Importar colección y entorno y seleccionar `CLAB - Acceso directo local`. Para E2, configurar `baseUrl` con la URL HTTPS del Gateway, sin barra final ni prefijo de ruta. Para una ejecución futura, cargar localmente un `token` válido de Identidad. `idReserva` identifica el recurso consultado o cancelado. `claveCreacion` es un UUID por intención de creación: conservarlo con el mismo cuerpo para reintentar y cambiarlo al iniciar una reserva distinta. La retención contractual de la clave es de 24 horas.

Las rutas de negocio no están implementadas en el esqueleto de E1. Las respuestas guardadas son ejemplos del contrato. Los GET usan parámetros de consulta o de ruta y no llevan cuerpo. Solo POST y PATCH reciben JSON. No guardar tokens reales en Git.

## Historial de origen

El historial procede de [GA-TL-03-SUM](https://github.com/Danxxx777/GA-TL-03-SUM-Taller-de-dise-o-y-documentaci-n-del-API-REST-con-OpenAPI-3). La integración conserva los commits originales y sus fechas; no reescribe su autoría ni sus identificadores:

- `6b273ad`: creación del repositorio, 1 de diciembre de 2026.
- `b2749da`: base del contrato y colección, 1 de diciembre de 2026.
- `7370253`: exclusiones de temporales LaTeX, 2 de diciembre de 2026.

El PR #5 integró esta base a `main` en `e478a74`. El historial se consulta con `git log --graph --oneline --all`.

## Compilación

Desde `/docs/`, compilar el informe con pdfLaTeX. Para regenerar la portada del SGA se conserva su fuente de XeLaTeX:

```powershell
pdflatex -interaction=nonstopmode -halt-on-error diseno-api.tex
pdflatex -interaction=nonstopmode -halt-on-error diseno-api.tex
xelatex -interaction=nonstopmode -halt-on-error sga.tex
```

## Cierre de entrega

La revisión final se abrió en [editor.swagger.io](https://editor.swagger.io/) y se verificaron las cinco operaciones. La [captura fechada](../../evidencias/validacion-swagger-revision-final.jpg) se tomó con la distribución local de Swagger Editor 4.14.8 y el reloj del sistema en la zona America/Guayaquil. La [captura anterior](../../evidencias/validacion-swagger.png) y las imágenes de `evidencias/postman/` documentan la revisión previa. Las respuestas guardadas en la colección actual son ejemplos de contrato.

Para el SGA se usa únicamente [el PDF de una página](../../docs/sga.pdf), con la URL completa del repositorio. El [informe técnico](../../docs/diseno-api.pdf) incluye la declaración de uso de IA y permanece en `/docs/`.

Debe cotejarse el diseño con la retroalimentación de FORM-TL-02; no se ha recibido una confirmación de esa revisión. La implementación y sus pruebas pertenecen a la actividad posterior.

El cierre es el 5 de diciembre de 2026 a las 23:59, hora de Ecuador. Los commits y el push los realizo personalmente. La retroalimentación posterior se atiende mediante el issue del docente, indicando los cambios aplicados.

## Integración al PFC

La revisión final parte de `e478a74`, que ya incorpora el historial del taller. La rama local `codex/ga-tl03-entrega` reúne los cambios para que el responsable del aporte revise, confirme y publique su propia contribución.
