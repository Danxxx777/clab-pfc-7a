# C4 nivel 3 de Reservas y Agenda

Propuesta para la confirmación de una reserva en E2, basada en ADR-001. El
límite del diagrama es el contenedor Reservas y Agenda. Los demás servicios
y el almacén se muestran como dependencias externas a ese contenedor.

```mermaid
flowchart LR
    gateway["Contenedor · Gateway"]
    identidad["Contenedor · Identidad y Académico"]
    laboratorios["Contenedor · Laboratorios y Recursos"]
    base[("Almacén · PostgreSQL de Reservas")]

    subgraph reservas["Contenedor · Reservas y Agenda"]
        api["Componente · API de reservas"]
        confirmar["Componente · Confirmación de reservas"]
        autorizacion["Componente · Cliente de autorización"]
        catalogo["Componente · Cliente de catálogo"]
        agenda["Componente · Persistencia de agenda"]
    end

    gateway -->|"Envía solicitud autenticada por HTTP"| api
    api -->|"Solicita confirmar una franja"| confirmar
    confirmar -->|"Verifica permiso para reservar"| autorizacion
    autorizacion -->|"Consulta autorización por HTTP"| identidad
    confirmar -->|"Verifica estado operativo del laboratorio"| catalogo
    catalogo -->|"Consulta catálogo por HTTP"| laboratorios
    confirmar -->|"Solicita comprobar y registrar la ocupación"| agenda
    agenda -->|"Bloquea por laboratorio, comprueba solapamiento y guarda en una transacción"| base
```

En E1 existe una consulta HTTP de comprobación de Reservas a Laboratorios.
El flujo del diagrama requiere confirmar con Desarrollo los contratos de
autorización y catálogo, así como el tratamiento de sus fallos. La validación
del estado operativo precede a la transacción local de agenda. El cierre
operativo concurrente queda sujeto al diseño de coordinación de ADR-001.
