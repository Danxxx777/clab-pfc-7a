# GA-TL-03 SUM · Diseño y documentación del API REST con OpenAPI 3

**Autor:** Carlos Alexander Manotoa Alava · Aplicaciones Distribuidas (ISR-701) · Equipo del PFC EGLM

Entrega individual del taller sobre **Reservas y Agenda** de **CLAB (Computer Laboratory Administration System)**. El contrato define cinco operaciones para consultar disponibilidad, crear reservas, listarlas, consultar su detalle y cancelarlas.

## Proyecto y sección de referencia

- **PFC:** [CLAB · Proyecto Fin de Curso](https://github.com/Danxxx777/clab-pfc-7a).
- **Entrega 2:** [Arquitectura de microservicios, sección «Diagrama C4 de nivel 3»](https://github.com/Danxxx777/clab-pfc-7a/blob/e478a74/docs/e2/02_arquitectura.tex#L1-L17).
- **Servicio:** [C4 de componentes de Reservas y Agenda](https://github.com/Danxxx777/clab-pfc-7a/blob/e478a74/docs/diagramas/c4-componentes-reservas-e2.md). El flujo de confirmación sirve de base para el contrato de este taller.
- **Requisitos de origen:** [historias de usuario de E1](https://github.com/Danxxx777/clab-pfc-7a/blob/e478a74/docs/Byron.tex#L197-L305) y [casos de uso CU-01 y CU-02 de CLAB](https://github.com/Danxxx777/clab-pfc-7a/blob/e478a74/evidencias/antecedentes/CLAB-informe-original-2026.pdf#page=25).

## Entregables

- [Contrato OpenAPI 3.0.3](docs/api/openapi.yaml).
- [Colección de Postman](docs/api/clab.postman_collection.json) y [entorno](docs/api/clab.postman_environment.json).
- [Informe de diseño](docs/diseno-api.tex) y [PDF compilado con el anexo del C4](docs/diseno-api.pdf).
- [Matriz de trazabilidad](docs/api/matriz-reservas-agenda.md) y [diagrama editable de componentes](docs/diagramas/c4-componentes-reservas.drawio).
- [Validación en Swagger Editor con fecha y hora del sistema](evidencias/validacion-swagger-editor.png).
- [Portada individual para el SGA](docs/sga-carlos-manotoa.pdf) y [fuente LaTeX](docs/sga-carlos-manotoa.tex).

## Contrato y evidencias

El diagrama editable amplía la vista de E2 con las consultas y la cancelación. La matriz identifica los requisitos de Agenda, las dependencias de Identidad y la regla que impide cancelar una reserva completada.

La captura del 4 de diciembre de 2026 a las 20:04 muestra el sitio oficial de Swagger Editor, las cinco operaciones y el reloj del sistema en la zona America/Guayaquil. El archivo que se cargó y validó corresponde al SHA-256 `0af9543212c385dc9e2a8a6c585f152ebdf8bddea4644bf12571927d3953bc14`.

El informe incluye la tabla del aporte individual y cita la procedencia del contrato y la colección de base. El historial de este repositorio registra los archivos de la entrega.

## Validación en Swagger Editor

1. Abre [Swagger Editor](https://editor.swagger.io/) y carga `docs/api/openapi.yaml` con **File → Import File**.
2. Comprueba que se muestren las cinco operaciones de Reservas y Disponibilidades. Revisa que el editor no indique errores.
3. Si cambia el YAML, repite la validación antes de publicar. Guarda la captura con la URL del editor y el reloj del sistema visibles y actualiza la huella con `sha256sum docs/api/openapi.yaml`.

## Uso de Postman

1. En Postman, usa **Import** para cargar la colección y el entorno de `docs/api/`. Selecciona el entorno **CLAB - Acceso directo local**. [Guía de importación de Postman](https://learning.postman.com/docs/getting-started/importing-and-exporting/importing-data/#import-postman-native-data)
2. Abre las cinco solicitudes de la colección y compara sus respuestas guardadas con los ejemplos del YAML.
3. Para ejecutar cuando el servicio esté disponible, configura `baseUrl` con la URL HTTPS del Gateway de E2, sin barra final ni el sufijo `/api/v1`. Para acceso directo de desarrollo, usa `http://localhost:8082` si Agenda escucha en ese puerto.
4. Introduce un JWT válido en el valor local de `token`. Ajusta los identificadores y fechas a los datos del entorno. Genera una `claveCreacion` nueva para cada solicitud de creación y conserva la misma clave y el mismo cuerpo al reintentar. El entorno que se comparte debe conservar `token` vacío.

Las respuestas guardadas son ejemplos del contrato. La reserva `100` aparece como `completada` en el listado y en el detalle. Al intentar cancelarla al final de su franja, el ejemplo devuelve `409 ESTADO_INCOMPATIBLE`. El identificador `987654` representa un recurso inexistente. Los ejemplos de `401` se guardaron sin autenticación y muestran el desafío `Bearer`.

## Compilación de los PDF

Desde la raíz del repositorio, compila el informe y la portada con XeLaTeX. Los PDF utilizan Times New Roman. Los fuentes permiten TeX Gyre Termes cuando esa fuente no está instalada.

```sh
cd docs
xelatex -interaction=nonstopmode -halt-on-error diseno-api.tex
xelatex -interaction=nonstopmode -halt-on-error diseno-api.tex
xelatex -interaction=nonstopmode -halt-on-error sga-carlos-manotoa.tex
```

## Entrega

1. Comprueba desde GitHub que los enlaces de este README abran el YAML, la colección, el informe y la evidencia.
2. En el SGA, entrega únicamente la [portada individual de una página](docs/sga-carlos-manotoa.pdf), con la URL completa de este repositorio en una sola línea.
3. Cuando el docente publique su retroalimentación en GitHub, aplica los cambios pertinentes, verifica los archivos afectados y responde en el issue antes de implementar el contrato en PE-U2.
