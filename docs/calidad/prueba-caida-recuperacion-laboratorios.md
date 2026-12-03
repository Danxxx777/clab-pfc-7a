# Caída y recuperación de Laboratorios en CLAB

El 2 de diciembre de 2026 a las 22:57, hora de Ecuador continental, se ejecutó la prueba sobre el commit `62c286a3064271df0119e3d14d17981a2520680a`, en Linux x86_64 con Eclipse Temurin 25.0.5.1. Se hizo una solicitud a `GET /api/reservas/comunicacion` antes de detener Laboratorios, mientras estaba detenido y después de reiniciarlo. El proceso de Reservas se mantuvo activo durante toda la prueba. Se registró el tiempo total de cada solicitud con `curl`. [Procedimiento de E1](https://github.com/Danxxx777/clab-pfc-7a/blob/62c286a3064271df0119e3d14d17981a2520680a/README.md) · [Documentación de curl](https://curl.se/docs/manpage.html#-w)

| Estado de Laboratorios | HTTP esperado | HTTP observado | Tiempo total | Respuesta |
|---|---:|---:|---:|---|
| En ejecución | `200` | `200` | 3,896 ms | Reservas devolvió la información de Laboratorios. |
| Detenido | `503` | `503` | 19,948 ms | «No se pudo consultar el servicio de laboratorios». |
| Reiniciado | `200` | `200` | 6,466 ms | Reservas volvió a devolver el mismo cuerpo JSON de la primera solicitud. |

**Resultado.** Los tres códigos coincidieron con lo esperado. Reservas informó que su dependencia estaba indisponible y recuperó la comunicación tras reiniciar Laboratorios, sin reiniciar Reservas. Los tiempos corresponden a una solicitud local por etapa. La validación de RNF-01 sigue pendiente de ejecutar la consulta real de disponibilidad con 50 usuarios virtuales concurrentes durante 10 minutos de carga estable. [Pruebas de robustez en microservicios](https://doi.org/10.1016/j.jss.2023.111857) · [RNF-01 de CLAB](https://github.com/Danxxx777/clab-pfc-7a/blob/62c286a3064271df0119e3d14d17981a2520680a/docs/Carlos.tex)
