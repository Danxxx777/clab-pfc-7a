# Cierre de los aportes de Desarrollo — E2

## Estado y procedencia

Este cierre documental no añade endpoints ni cambia la versión del contrato:
OpenAPI 3.0.3, contrato CLAB 0.5.0, 50 rutas y 69 operaciones.
Distingo 17 operaciones implementadas de 52 diseñadas; no doy por implementados
los dieciséis RF/HU completos. Mantengo los cuatro dominios de ADR-001 y el
fallo cerrado de ADR-004, sin cambiar decisiones ni atribuir aprobación grupal.

| Incremento publicado | Commit | Aporte de Desarrollo |
|---|---|---|
| Base E2 | [`c541d2c`](https://github.com/Danxxx777/clab-pfc-7a/commit/c541d2c7b0ff8a4a7f2343870d9e8ba491bdfe6a) | Gateway, Identidad y perfiles protegidos. |
| Contrato | [`210aabd`](https://github.com/Danxxx777/clab-pfc-7a/commit/210aabd05f124602678ff9c7f0fdc71ffedb17be) | Cobertura de diseño de dieciséis RF/HU. |
| Catálogo | [`0c9bf0f`](https://github.com/Danxxx777/clab-pfc-7a/commit/0c9bf0f537a2d465d4f2d15e63f200875331f180) | Persistencia y alcance por laboratorio. |
| Reservas | [`dbb9ac1`](https://github.com/Danxxx777/clab-pfc-7a/commit/dbb9ac136bb74fab8eee99962126435948e234e8) | Confirmación, consultas propias, disponibilidad e idempotencia. |
| Sesión | [`e4ecd6a`](https://github.com/Danxxx777/clab-pfc-7a/commit/e4ecd6a) | Renovación y cierre transaccionales. |
| Fix mínimo | [`995588e`](https://github.com/Danxxx777/clab-pfc-7a/commit/995588e3f677cbf0be6ce4724863de817151b2c6) | Exclusión del entorno virtual; no lo cuento como incremento completo. |

Los enlaces identifican contenido publicado; no certifican participación
personal en una ejecución, fotografías, video, issues o sesiones de trabajo.
Las decisiones de Arquitectura y la integración Compose de Calidad conservan
su autoría. No incluyo el futuro hash de este cierre como si ya existiera.

## Alcance ejecutable

- Gateway: rutas registradas, verificación de sesión, cuota local por proceso
  y errores controlados. No es una cuota distribuida.
- Identidad: credenciales BCrypt, JWT de 900 s, sesión persistente,
  intersección de permisos, validación académica interna, refresh opaco
  rotatorio y cierre propio.
- Laboratorios: cuatro operaciones de catálogo, acceso por recurso,
  migración aditiva, auditoría y cambio local transaccionales.
- Reservas: cinco operaciones; propietario de sesión, referencias académicas
  y catálogo por REST, intervalos UTC, exclusión global e idempotencia de 24 h.
- Dos interfaces internas de Identidad, no expuestas por Gateway.

Para preparar datos y ejecutar cada flujo:
[integración](integracion-e2.md), [catálogo](laboratorios-e2.md),
[Reservas](reservas-e2.md), [sesión/resiliencia](seguridad-e2.md).
La cuenta bootstrap no obtiene privilegios automáticamente. Roles, referencias
académicas y asignaciones requieren administración SQL local explícita.
No inventar datos académicos reales ni borrar volúmenes para reiniciar una prueba.

## Evidencia por nivel

| Nivel | Comprobación disponible | Lo que no acredita |
|---|---|---|
| Contrato estático | 69 operaciones, 678 referencias, 983 comprobaciones de ejemplos y tres contrapruebas. | Endpoints diseñados funcionando. |
| Documentación local | Inventario de 69 filas, 16 índices RF/HU y claves citadas consistentes. | DOI, indexación o cumplimiento grupal. |
| Componentes Maven | 56 pruebas: 18 Identidad, 14 Gateway, 9 Laboratorios y 15 Reservas. | Despliegue PostgreSQL/Compose. |
| Integración asistida | Cuatro JAR y tres bases H2 TCP, 48 respuestas contrastadas y dos pares concurrentes por estado. | Ejecución personal ni rendimiento bajo carga. |
| Regresión E1 | Dos JAR, cuatro casos de diagnóstico sin perfil E2. | Demostración autenticada E2. |
| LaTeX | Compilación acumulativa con Biber y referencias resueltas. | Revisión visual ni PDF final publicado. |
| Reporte de Calidad | Ejecución del diagnóstico con PostgreSQL/Compose, con su procedencia y revisión. | Validación automática de los incrementos posteriores. |

Los casos H2 incluyen fallo de Laboratorios sin nuevas filas de reserva,
auditoría, cambio o idempotencia; rollback; persistencia al recrear procesos;
una sola confirmación concurrente; una sola rotación concurrente; y rechazo
del token cerrado tanto por Gateway como por servicio.
No sumar cantidades de incrementos sucesivos como pruebas independientes de
todas las funcionalidades: parte de los casos se repite como regresión.
El entorno asistido usa Temurin 27.0.1.1 con objetivo Java 25, no Java 25 exacto.

## Comprobaciones reproducibles

Desde la raíz, con las dependencias indicadas en el README de Desarrollo:

```sh
java -version
sh ./mvnw -B -ntp clean verify
python scripts/validar_openapi.py
python scripts/validar_documentacion_desarrollo.py
```

En Windows usar `.\mvnw.cmd`; elegir `python`, `python3` o el Python del entorno
virtual según el sistema. Los validadores usan las dependencias fijadas en
`scripts/requirements-openapi.txt`. No subir el entorno virtual ni `target/`.
Para LaTeX seguir las instrucciones del README general sin reemplazarlo.
No incluyo fixtures H2 o resultados asistidos como evidencias personales.

## Guion propuesto de demostración E2

Es un procedimiento pendiente de ejecución personal, no una grabación realizada.
Coordinar la duración del segmento con el video grupal de 5–7 minutos.

1. Mostrar rostro y rol; explicar Gateway, Identidad y bases separadas.
2. Con el despliegue del equipo y un entorno local sin secretos visibles,
   mostrar arranque saludable y revisión exacta del código usado.
3. Validar OpenAPI y la documentación; explicar que 17 operaciones se ejecutan
   y las demás describen diseño, no cobertura completa.
4. Llamar al diagnóstico protegido por Gateway sin token: esperar 401.
5. Obtener sesión sin imprimir contraseña, JWT o refresh; llamar con token:
   esperar 200. La guía de integración contiene una petición Python segura.
6. Detener solo Laboratorios: esperar 503 en diagnóstico y recuperación a 200
   al restaurarlo, sin reiniciar Reservas.
7. Si se demuestra creación, preparar antes los permisos y referencias reales:
   usar una clave nueva y franja libre, esperar 201; repetir misma clave/cuerpo,
   esperar 200 con el mismo id. No sustituir este caso por el diagnóstico.
8. Para demostrar fallo de creación, detener Laboratorios y comprobar 503
   con otra franja/clave y conteos sin cambios en las cuatro tablas de Reservas.
9. Mostrar renovación y cierre sin tokens visibles: access anterior rechazado,
   sucesor autorizado y 204 al cerrar; repetir consulta con token cerrado: 401.
10. Explicar límites: sin TLS, sin barreras, solo reservas propias y bloqueo global.

Los códigos anteriores son **resultados esperados** hasta que el integrante
ejecute y registre su propia prueba. No mostrar `.env`, salidas de configuración
con secretos resueltos, hash BCrypt, cabeceras Authorization o cuerpos de login.
Un timeout de Gateway no prueba rollback: consultar clave idempotente de Reserva;
una rotación con respuesta perdida necesita otro login.

## Pendientes antes de considerar cerrado el despliegue

- Validar los incrementos actuales con PostgreSQL/Compose desde clon limpio.
- Comprobar runtime Java 25 exacto y revisar visualmente el PDF integrado.
- Repetir la demostración personal y producir las evidencias reales acordadas.
- Mantener pendientes los alcances administrativos de Reservas, cancelaciones,
  bloqueos, barreras, feeds, Información y Avisos, TLS y circuit breaker.
- Verificar el conjunto bibliográfico integrado con Calidad/Documentación;
  [fuentes E2](fuentes-e2.md) solo revisa dos referencias utilizadas aquí.

La entrega E2 pide diseño completo y prueba mínima, no implementar todas las
operaciones de la siguiente etapa. No oculto limitaciones por llamar a este
documento “cierre”.

## Dependencias del cierre integrado

Documentación debe integrar las secciones, tabla de aportes y enlaces reales,
bitácora, requisitos editoriales y PDF del SGA según su responsabilidad.
Calidad conserva la validación PostgreSQL/Compose, secretos y revisión visual.
Fotografías, participación en video y ejecución personal no se sustituyen
por resultados automatizados.

En `docs/main.tex` hay una declaración heredada que describe la revisión
inicial como dos servicios sin persistencia y cuatro servicios solo diseñados.
No la modifico porque pertenece a la integración/declaración grupal.
Documentación debe contextualizarla como antecedente para que no contradiga
el estado actual expuesto en E2, conservando su autoría y declaración previa.
No modifico la matriz grupal, ADR, Compose, Dockerfiles ni README general.
