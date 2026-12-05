# GA-TL-03 — Roger Steven Garcia Sangoquiza

## Propósito y alcance

Documento mi propuesta del API REST de **Reservas y Agenda** de CLAB para el taller individual GA-TL-03. Tomo como referencia los requisitos RF-04, RF-05 y RF-06 del informe de CLAB y el [C4 de componentes de E2](../../diagramas/c4-componentes-reservas-e2.md).

No me atribuyo el desarrollo previo de CLAB ni presento este contrato como una integración con su servidor. Delimito reservas individuales, sin cubrir la planificación semestral completa.

## Contrato

Publico mi diseño en [`openapi.yaml`](openapi.yaml), con OpenAPI 3.0.3.

| Método | Ruta | Requisito |
|---|---|---|
| GET | `/api/v1/reservas` | RF-05: consulta paginada |
| POST | `/api/v1/reservas` | RF-05 y RF-06: creación y conflictos |
| GET | `/api/v1/reservas/{reservaId}` | RF-05: consulta individual |
| PATCH | `/api/v1/reservas/{reservaId}` | RF-05: cancelación |
| GET | `/api/v1/laboratorios/{laboratorioId}/disponibilidades` | RF-04: disponibilidad |

Aplico Bearer JWT a las cinco operaciones y distingo autenticación (401) de autorización (403). Mantengo un único esquema de error. Uso 409 para conflictos de disponibilidad, estado o clave de idempotencia.

## Consulta en Swagger Editor

1. Abro [Swagger Editor](https://editor.swagger.io/).
2. Importo `openapi.yaml` mediante la opción de importar archivo.
3. Reviso los errores del editor antes de registrar la evidencia.

Uso `https://reservas.clab.example` como dirección ilustrativa, no como servidor operativo. Los ejemplos contienen datos ficticios y no son resultados experimentales. Para probar contra una implementación necesitaré configurar una URL real y obtener un JWT del servicio de identidad.

## Estado y limitaciones

He comprobado localmente la estructura OpenAPI mediante `openapi-spec-validator` 0.9.0 y 27 ejemplos de parámetros, cuerpos y respuestas mediante `openapi-schema-validator` 0.9.0. También he comprobado las cinco operaciones, sus códigos obligatorios, las referencias internas, JWT global y el esquema uniforme de error. Estas comprobaciones no sustituyen la validación en Swagger Editor ni las pruebas contra un servidor.

He preparado el contrato y su documentación inicial. Mantengo pendientes la colección Postman, la justificación LaTeX con PDF y la captura real de validación en Swagger Editor con fecha y hora visibles. No afirmo haber ejecutado las operaciones contra un servidor ni comprobado concurrencia, permisos o integración funcional.

## Autoría y uso de IA

Identifico esta carpeta como mi entrega individual: Roger Steven Garcia Sangoquiza, séptimo semestre, paralelo A, carrera de Software, Universidad Técnica Estatal de Quevedo.

Declaro el uso de un asistente de IA para preparar el contrato, la documentación y las comprobaciones locales. No atribuyo a esa asistencia una revisión personal, una ejecución experimental ni evidencias que todavía no he realizado.
