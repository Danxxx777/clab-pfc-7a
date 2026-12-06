# Fuentes de las secciones de Desarrollo E2

## Alcance de esta revisión

Reutilizo dos referencias ya presentes en `docs/referencias.bib`, sin cambiar
sus entradas ni atribuirme las fuentes aportadas por compañeros.
Contrasto sus metadatos y resúmenes publicados por Crossref con las afirmaciones
acotadas que añado a las secciones propias. No presento esta revisión como
lectura íntegra de los artículos, auditoría de toda la bibliografía o prueba
independiente de indexación de las revistas.

## Referencias académicas utilizadas

### Control de acceso

Algimantas Venčkauskas, Donatas Kukta, Šarūnas Grigaliūnas y Rasa Brūzgienė,
“Enhancing Microservices Security with Token-Based Access Control Method,”
*Sensors*, vol. 23, n.º 6, art. 3363, 22 de marzo de 2023.
DOI: https://doi.org/10.3390/s23063363

- Clave existente: `venckauskas2023Autorizacion`.
- Registro contrastado: https://api.crossref.org/works/10.3390/s23063363
- Coinciden título, autores, revista, volumen, número, artículo y fecha.
- El resumen trata riesgos de seguridad y separación de autenticación externa
  y autorización interna; lo cito como contexto en `docs/e2/06_seguridad.tex`.
- No atribuyo al artículo nuestro esquema SQL, la consulta de sesión por REST,
  la rotación de refresh ni resultados experimentales de CLAB.

### Inyección de fallos y carga

Amro Al-Said Ahmad, Lamis F. Al-Qora’n y Ahmad Zayed,
“Exploring the impact of chaos engineering with various user loads on cloud
native applications: an exploratory empirical study,” *Computing*,
vol. 106, n.º 7, pp. 2389–2425, julio de 2024.
DOI: https://doi.org/10.1007/s00607-024-01292-z

- Clave existente: `alSaidAhmad2024Fallos`.
- Registro contrastado: https://api.crossref.org/works/10.1007/s00607-024-01292-z
- Coinciden título, autores, revista, volumen, número y páginas. La entrada
  usa julio de 2024, fecha del número impreso; el registro indica publicación
  en línea el 5 de mayo de 2024. No confundo ambas fechas.
- El resumen describe retardos con distintas cargas y medición de latencia y
  throughput. Lo cito en `docs/e2/08_resiliencia.tex` para delimitar el alcance.
- Nuestras pruebas de caída y timeout no reproducen esos experimentos ni
  permiten extrapolar su rendimiento a CLAB.

Ambos artículos son de 2023–2024. No agrego estas dos referencias como si fueran
nuevas frente a E1 ni certifico con ellas el mínimo grupal de cuatro nuevas,
doce totales o seis artículos indexados: esa comprobación global sigue siendo
del cierre integrado con Calidad y Documentación.

## Especificación técnica

OpenAPI Initiative, *OpenAPI Specification*, versión 3.0.3,
20 de febrero de 2020:
https://spec.openapis.org/oas/v3.0.3.html

Consulto Operation Object, Responses Object, Schema Object y Security
Requirement Object para interpretar parámetros, respuestas y seguridad.
`openapi: 3.0.3` es la versión del estándar; `info.version: 0.5.0` es la del
contrato CLAB. `x-estado`, `x-servicio` y `x-permiso` son extensiones locales:
OpenAPI no implementa permisos ni valida transacciones al leerlas.

Es una especificación normativa, no un artículo reciente ni evidencia de
ejecución. Su fecha de 2020 queda fuera de la ventana académica de cinco años:
no la cuento en los mínimos bibliográficos exigidos.

## Verificación local de citas

`scripts/validar_documentacion_desarrollo.py` comprueba que las claves citadas
por las secciones propias existan en las bibliografías integradas.
Eso no demuestra resolución de DOI, metadatos exactos, lectura completa,
indexación ni pertinencia: el contraste de las dos referencias se describe
arriba de forma separada y limitada.
