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
| [`openapi.yaml`](openapi.yaml) | Borrador con cinco operaciones, esquemas, ejemplos, paginación, Bearer JWT y errores comunes. Pendiente de validar en Swagger Editor. |
| [`clab.postman_collection.json`](clab.postman_collection.json) | Cinco solicitudes y once respuestas de ejemplo a partir del contrato. Pendiente de importar y revisar en Postman. |
| [`clab.postman_environment.json`](clab.postman_environment.json) | Entorno con `baseUrl`, `token`, `idReserva` y `claveReserva`. El token está vacío. |
| `evidencias/validacion-swagger.png` | Captura propia de la validación sin errores, con fecha y hora del sistema visibles. |
| `diseno-api.tex` y `diseno-api.pdf` | Informe de una a dos páginas con justificación de las decisiones REST, tabla de operaciones y requisitos, tabla de aportes reales y declaración de uso de IA. |
| `sga.pdf` | Carátula de una sola página con los datos identificativos del equipo y la URL pública completa del PFC en una línea. Es el único PDF que se entrega en el SGA. |

El historial del contrato o de la colección debe registrar los commits
propios de cada integrante. Cuando el docente abra el issue de
retroalimentación, responder con los cambios aplicados antes de PE-U2.
