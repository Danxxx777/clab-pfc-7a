# GA-TL-03 — Roger Steven Garcia Sangoquiza

## Propósito y alcance

Documento mi propuesta del API REST de **Reservas y Agenda** de CLAB para el taller individual GA-TL-03. Tomo como referencia RF-04, RF-05 y RF-06 del informe de CLAB y el [C4 de componentes de E2](../../diagramas/c4-componentes-reservas-e2.md).

No me atribuyo el desarrollo previo de CLAB ni presento este contrato como una integración con su servidor. Delimito reservas individuales, sin cubrir la planificación semestral completa.

## Archivos de mi entrega

- Documento el contrato OpenAPI 3.0.3 en [`openapi.yaml`](openapi.yaml).
- Incluyo cinco solicitudes y 34 respuestas de ejemplo en [`clab.postman_collection.json`](clab.postman_collection.json).
- Defino URL base y token vacío en [`clab.postman_environment.json`](clab.postman_environment.json).
- Justifico mi diseño en [`diseno-api.tex`](diseno-api.tex) y su [`PDF de dos páginas`](diseno-api.pdf).
- Incluyo mi [captura de Swagger Editor](evidencias/validacion-swagger.png), con el contrato y sus cinco operaciones visibles.

## Operaciones y trazabilidad

| Método | Ruta | Requisito |
|---|---|---|
| GET | `/api/v1/reservas` | RF-05: consulta paginada |
| POST | `/api/v1/reservas` | RF-05 y RF-06: creación y conflictos |
| GET | `/api/v1/reservas/{reservaId}` | RF-05: consulta individual |
| PATCH | `/api/v1/reservas/{reservaId}` | RF-05: cancelación |
| GET | `/api/v1/laboratorios/{laboratorioId}/disponibilidades` | RF-04: disponibilidad |

Aplico Bearer JWT a las cinco operaciones y distingo autenticación (401) de autorización (403). Mantengo un único esquema de error. Uso 409 para conflictos de disponibilidad, estado o clave de idempotencia. Uso 201 en creaciones nuevas y 200 en POST solo para reproducir una creación previa con igual clave y cuerpo.

## Consulta y uso

1. Abro [Swagger Editor](https://editor.swagger.io/), importo `openapi.yaml` y reviso los errores del editor.
2. Importo la colección y el entorno JSON en Postman; selecciono el entorno **CLAB — Roger — entorno de ejemplo**.
3. Consulto las respuestas guardadas como ejemplos documentales, no como resultados de ejecución.
4. Solo para probar un servidor compatible configuro `baseUrl` con su origen, sin `/api/v1` ni barra final, y `token` con un JWT válido obtenido del servicio de identidad.

Uso `https://reservas.clab.example` como dirección ilustrativa, no como servidor operativo. Mantengo el token vacío en los archivos públicos. Antes de una prueba futura adapto los identificadores y las franjas, porque las fechas fijas de ejemplo no representan datos vigentes indefinidamente. En POST cambio `Idempotency-Key` para una creación nueva y conservo la clave solo al reintentar el mismo intento lógico.

Para recompilar mi justificación ejecuto `pdflatex -interaction=nonstopmode -halt-on-error diseno-api.tex` dos veces en esta carpeta, con una distribución TeX que incluya español, `geometry`, `tabularx`, `booktabs` y `hyperref`.

## Comprobaciones y estado

He comprobado localmente la estructura OpenAPI mediante `openapi-spec-validator` 0.9.0 y 27 ejemplos de parámetros, cuerpos y respuestas mediante `openapi-schema-validator` 0.9.0. También he comprobado las cinco operaciones, sus códigos obligatorios, las referencias internas, JWT global y el esquema uniforme de error.

He validado la colección contra el esquema oficial Postman 2.1 y comprobado la concordancia de sus cinco solicitudes y 34 respuestas guardadas con el contrato. He compilado la justificación y comprobado sus dos páginas.

Documento mi contrato cargado en Swagger Editor mediante la [captura de validación](evidencias/validacion-swagger.png), con las cinco operaciones y la indicación «Fri 4 Dec 21:36» del sistema visibles. No observo mensajes de error en la imagen.

No afirmo haber ejecutado las operaciones contra un servidor ni comprobado concurrencia, permisos, rendimiento o integración funcional. Los ejemplos contienen datos ficticios.

## Autoría y uso de IA

Identifico esta carpeta como mi entrega individual: Roger Steven Garcia Sangoquiza, séptimo semestre, paralelo A, carrera de Software, Universidad Técnica Estatal de Quevedo.

Declaro el uso de un asistente de IA para preparar el contrato, la documentación y las comprobaciones.
