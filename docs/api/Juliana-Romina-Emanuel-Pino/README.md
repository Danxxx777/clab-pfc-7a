# GA-TL-03 SUM — Juliana Romina Emanuel Pino

Taller individual de diseño y documentación del API REST con OpenAPI 3.
Cierre el sábado 5 de diciembre de 2026 a las 23:59, hora de Ecuador.

## Alcance del contrato

El microservicio principal de CLAB es **Reservas y Agenda**. El
[diagrama C4 de componentes](../../diagramas/c4-componentes-reservas-e2.md)
muestra el flujo de confirmación de una reserva. Las historias HU-04, HU-05
y HU-06 en [el documento de requisitos](../../Byron.tex) permiten revisar
la correspondencia con los requisitos RF-04, RF-05 y RF-06.

## Archivos por incorporar

| Archivo o carpeta | Qué debe contener |
| --- | --- |
| [`openapi.yaml`](openapi.yaml) | Borrador con cinco operaciones, esquemas, ejemplos, paginación, Bearer JWT y errores comunes. Swagger Editor mostró cero errores y cero advertencias. Pendiente de guardar la captura con fecha y hora. |
| [`clab.postman_collection.json`](clab.postman_collection.json) | Cinco solicitudes y once respuestas de ejemplo a partir del contrato. Importada y revisada en Postman como colección de ejemplos. |
| [`clab.postman_environment.json`](clab.postman_environment.json) | Entorno con `baseUrl`, `token`, `idReserva` y `claveReserva`. El token está vacío. |
| [Captura de Postman](evidencias/postman/creacion-201.png) | Ejemplo guardado de creación con respuesta 201 y entorno CLAB activo. |
| [Captura de Swagger Editor](evidencias/validacion-swagger.png) | Vista del contrato con sus cinco operaciones. La fecha y hora del sistema no aparecen en esta captura. |
| [Fuente LaTeX](diseno-api.tex) y [PDF](diseno-api.pdf) | Borrador de una a dos páginas con justificación de las decisiones REST, tabla de operaciones y requisitos, tabla de aportes reales y declaración de uso de IA. |
| [Carátula PDF](sga.pdf) y [fuente](sga.tex) | Carátula de una sola página con los datos identificativos del equipo y la URL pública completa del PFC en una línea. Es el único PDF que se entrega en el SGA. |

El historial del contrato o de la colección debe registrar los commits
propios de cada integrante. Cuando el docente abra el issue de
retroalimentación, responder con los cambios aplicados antes de PE-U2.

## Compilación

Desde esta carpeta, con pdfLaTeX y los paquetes fontenc, babel en español, geometry, tabularx e hyperref:

    pdflatex -interaction=nonstopmode -halt-on-error diseno-api.tex
    pdflatex -interaction=nonstopmode -halt-on-error sga.tex
