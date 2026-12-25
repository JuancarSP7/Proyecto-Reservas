# 📐 Diseño del `servicio-reservas`

Documento de diseño de la **fase 2**: qué se puede reservar, con qué reglas y cómo se guarda en la base de datos.
Se escribe **antes de programar** y sirve de guía durante el desarrollo. Si una decisión cambia, se actualiza aquí.

---

## 📋 Índice

1. [Objetivo del servicio](#1-objetivo-del-servicio)
2. [El centro: instalación, espacios y horario](#2-el-centro-instalación-espacios-y-horario)
3. [Actividades, aforos y precios](#3-actividades-aforos-y-precios)
4. [Cuota mensual y forma de pago](#4-cuota-mensual-y-forma-de-pago)
5. [Reglas de negocio](#5-reglas-de-negocio)
6. [Ciclo de vida de una reserva](#6-ciclo-de-vida-de-una-reserva)
7. [Cómo se crean las franjas](#7-cómo-se-crean-las-franjas)
8. [Modelo de datos](#8-modelo-de-datos)
9. [Relación con los otros microservicios](#9-relación-con-los-otros-microservicios)
10. [API prevista](#10-api-prevista)
11. [Fuera del alcance de esta fase](#11-fuera-del-alcance-de-esta-fase)

---

## 1. Objetivo del servicio

El `servicio-reservas` gestiona todo lo que se puede reservar en el centro deportivo:

- El **catálogo**: instalaciones, espacios (calles, pistas, salas) y actividades.
- Las **franjas**: cada hueco de una hora que se puede reservar.
- Las **reservas** de los usuarios, aplicando las reglas de aforo, horarios, límites y cancelaciones.
- Las **penalizaciones** por no presentarse a las clases.

> 💡 **Idea clave:** todo lo que se reserva es una **franja**, ya sea una clase de boxeo, una calle de la piscina o una pista de pádel. Así, el proceso de reserva es el mismo para todo.

---

## 2. El centro: instalación, espacios y horario

### Instalación

Se empieza con **una sola instalación**, el **Polideportivo Municipal**. El modelo de datos admite **varias instalaciones** desde el principio, y más adelante se añadirá una segunda para demostrarlo.

### Espacios

| Espacio | Cantidad | Tipo |
|---|---|---|
| Piscina: Calle 1 a Calle 8 | 8 | `CALLE_PISCINA` |
| Pista de atletismo: Calle 1 a Calle 8 | 8 | `CALLE_ATLETISMO` |
| Pista de pádel 1 a Pista de pádel 4 | 4 | `PISTA_PADEL` |
| Sala de combate | 1 | `SALA` |
| Sala de ciclo indoor | 1 | `SALA` |
| Sala de actividades dirigidas | 1 | `SALA` |
| Sala cuerpo y mente | 1 | `SALA` |

### Horario de apertura

| Días | Horario | Franjas al día |
|---|---|---|
| Lunes a viernes | 8:00 a 22:00 | 14 (la última, de 21:00 a 22:00) |
| Sábados y domingos | 9:00 a 14:00 | 5 (la última, de 13:00 a 14:00) |

**Todas las franjas duran una hora en punto:** empiezan en el minuto 0 y terminan exactamente una hora después (10:00-11:00, 11:00-12:00...).

> 📊 **Volumen:** un día entre semana, solo la piscina tiene 8 calles × 14 horas = **112 franjas**. Por eso las franjas se generan automáticamente (ver [apartado 7](#7-cómo-se-crean-las-franjas)).

### Días de cierre

El administrador gestiona los **días en los que el centro está cerrado**: festivos nacionales (Navidad, Día de la Constitución...), festivos locales, obras, averías, elecciones... Cada día de cierre tiene una **fecha** y un **motivo**.

Un día de cierre **no se generan franjas**, así que no se puede reservar nada. Si el administrador cierra un día que **ya tenía reservas**, se cancelan sus franjas y reservas, se avisa por correo y se devuelve el dinero de los espacios pagados ([RN-16](#5-reglas-de-negocio)).

> El cierre afecta a **toda la instalación**. Para cerrar un solo espacio (por ejemplo, la piscina por mantenimiento) se usará el campo `activo` de `espacios` (ver [apartado 11](#11-fuera-del-alcance-de-esta-fase)).

---

## 3. Actividades, aforos y precios

Hay tres tipos de actividad:

| Tipo | Qué es | Quién puede reservar | Precio |
|---|---|---|---|
| `CLASE` | Actividad con monitor y horario fijo | Solo socios con **cuota activa** | Incluida en la cuota |
| `USO_LIBRE` | Uso de un espacio compartido con otras personas | Cualquier usuario registrado | Se paga en cada reserva |
| `ALQUILER` | Uso de un espacio entero | Cualquier usuario registrado | Se paga en cada reserva |

### Uso libre y alquiler

| Actividad | Tipo | Espacios | Aforo por franja | Precio por reserva |
|---|---|---|---|---|
| Natación libre | `USO_LIBRE` | Calles de la piscina | 3 personas por calle | **5 €** por persona y hora |
| Atletismo libre | `USO_LIBRE` | Calles de la pista de atletismo | 2 personas por calle | **5 €** por persona y hora |
| Pádel | `ALQUILER` | Pistas de pádel | 1 reserva (la pista entera) | **20 €** por pista y hora |

En el pádel reserva **una persona**, y el resto de jugadores no necesitan estar registrados.

### Clases (incluidas en la cuota)

| Clase | Espacio | Aforo |
|---|---|---|
| Boxeo | Sala de combate | 12 |
| Ciclo indoor | Sala de ciclo indoor | 20 (una bici por persona) |
| Body pump | Sala de actividades dirigidas | 20 |
| Body combat | Sala de actividades dirigidas | 25 |
| Aerobic | Sala de actividades dirigidas | 25 |
| GAP | Sala de actividades dirigidas | 25 |
| Zumba | Sala de actividades dirigidas | 25 |
| Entrenamiento funcional / HIIT | Sala de actividades dirigidas | 15 |
| Yoga | Sala cuerpo y mente | 15 |
| Pilates | Sala cuerpo y mente | 15 |
| Estiramientos | Sala cuerpo y mente | 15 |
| Aquagym | Piscina (ocupa **2 calles**, por ejemplo la 7 y la 8) | 20 |

> 🏊 **El caso del aquagym:** mientras hay aquagym, las calles que ocupa **no se pueden reservar** para natación libre. Es un ejemplo de la regla [RN-13](#5-reglas-de-negocio): un espacio no puede tener dos usos a la misma hora.

---

## 4. Cuota mensual y forma de pago

- **Cuota mensual: 30 €.** Mientras está activa, el socio puede reservar **clases gratis**.
- **Espacios** (piscina, atletismo, pádel): se pagan **en cada reserva**, se tenga cuota o no.
- **Pasarela de pago:** **Stripe** en **modo de pruebas** (sin dinero real), dentro de un microservicio propio, el `servicio-pagos` (**fase 5**).

> 🧩 **Mientras no exista el `servicio-pagos`:** la fase 2 se construye **ya preparada** para los pagos (precios, importes y estado `PENDIENTE_PAGO`). Hasta la fase 5:
> - el pago se **simula** con un endpoint de pruebas que confirma la reserva;
> - la comprobación de la cuota se hace a través de una **interfaz** (`ComprobadorCuota`) con una implementación provisional que la da siempre por activa. En la fase 5 se sustituye por una que consulta al `servicio-pagos`, **sin tocar el resto del código**.

---

## 5. Reglas de negocio

| Código | Regla |
|---|---|
| **RN-01** | No se puede reservar una franja que ya está **llena** (aforo máximo). |
| **RN-02** | Un usuario no puede tener **dos reservas a la misma hora**. Como todas las franjas son de una hora en punto, "solaparse" es lo mismo que "empezar a la misma hora". |
| **RN-03** | Solo se puede reservar para **hoy** o para **mañana**. Las reservas para mañana se abren **a las 8:00** de hoy, para que nadie tenga ventaja por reservar de madrugada. |
| **RN-04** | No se puede reservar una franja que **ya ha empezado**. |
| **RN-05** | Cada usuario puede tener como máximo **2 reservas al día**, y solo **1 de pádel** al día. |
| **RN-06** | Las **clases** solo las pueden reservar los socios con **cuota activa**. No hay pago por clase suelta. |
| **RN-07** | Las reservas de **espacios** quedan en `PENDIENTE_PAGO` durante **10 minutos**, con la plaza bloqueada. Si no se pagan, se cancelan y la plaza se libera. |
| **RN-08** | Una reserva se puede **cancelar hasta 2 horas antes** del inicio. Con menos de 2 horas, ya no se puede cancelar. |
| **RN-09** | Si se cancela un **espacio pagado** a tiempo, **se devuelve el dinero**. |
| **RN-10** | Si un socio **no se presenta a una clase**, su reserva pasa a `NO_PRESENTADO`. En los espacios no hay penalización, porque ya están pagados. |
| **RN-11** | **Penalización:** 2 faltas a clases en 30 días = **7 días sin poder reservar clases**. Los espacios se pueden seguir reservando. |
| **RN-12** | Si el centro **cancela una clase** (por ejemplo, por enfermedad del monitor), se cancelan todas sus reservas y se **avisa por correo** a los inscritos. |
| **RN-13** | Un espacio **no puede tener dos usos a la misma hora**: ni dos clases en la misma sala, ni una clase y un uso libre en la misma calle (caso del aquagym). |
| **RN-14** | Todas las franjas **empiezan en punto, duran una hora** y están **dentro del horario de apertura**. |
| **RN-15** | Un **día de cierre** no se generan franjas, así que no se puede reservar nada. |
| **RN-16** | Si el administrador cierra un día que **ya tenía reservas**, se cancelan sus franjas y reservas, se avisa por correo a los afectados y se **devuelve el dinero** de los espacios pagados. |

---

## 6. Ciclo de vida de una reserva

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE_PAGO: Reserva de un espacio (piscina, atletismo, pádel)
    [*] --> CONFIRMADA: Reserva de una clase (incluida en la cuota)
    PENDIENTE_PAGO --> CONFIRMADA: Pago correcto en menos de 10 minutos
    PENDIENTE_PAGO --> CANCELADA: No se paga a tiempo
    CONFIRMADA --> CANCELADA: El usuario cancela (hasta 2 h antes) o el centro cancela la clase
    CONFIRMADA --> ASISTIDA: El monitor valida el código QR
    CONFIRMADA --> NO_PRESENTADO: Termina la clase sin validar el QR (solo clases)
    CANCELADA --> [*]
    ASISTIDA --> [*]
    NO_PRESENTADO --> [*]
```

| Estado | Significado |
|---|---|
| `PENDIENTE_PAGO` | Espacio reservado y plaza bloqueada, esperando el pago (máximo 10 minutos) |
| `CONFIRMADA` | Reserva válida: clase reservada o espacio pagado |
| `CANCELADA` | Cancelada por el usuario, por el centro o por no pagar a tiempo |
| `ASISTIDA` | El usuario ha acudido (se ha validado su código QR) |
| `NO_PRESENTADO` | El usuario no acudió a una clase. Cuenta para la penalización |

> 📱 **Código QR:** cada reserva tiene un **código único** (UUID) que irá dentro del QR del correo de confirmación (**fase 4**). No se usa el `id` de la reserva porque es un número fácil de adivinar. Hasta la fase 4, la asistencia se marcará con un endpoint para monitores.

---

## 7. Cómo se crean las franjas

| Actividades | Cómo se generan |
|---|---|
| **Uso libre y alquiler** (piscina, atletismo, pádel) | **Automáticamente** a partir del horario de apertura, para cada espacio. **No** se crean en las horas en las que el espacio está ocupado por una clase (aquagym). |
| **Clases** | A partir del **horario semanal** que define el administrador (por ejemplo, *"Boxeo: lunes, miércoles y viernes a las 18:00, en la Sala de combate, con el monitor X"*). |

Como solo se puede reservar para hoy y para mañana ([RN-03](#5-reglas-de-negocio)), **basta con generar las franjas del día siguiente**:

- Una **tarea programada** se ejecuta **cada noche** (por ejemplo, a las 00:30) y crea todas las franjas de **mañana**, mucho antes de que se abran las reservas a las 8:00.
- Si mañana es un **día de cierre**, no crea ninguna ([RN-15](#5-reglas-de-negocio)).
- Si un espacio está **inactivo**, no crea sus franjas.

Al crear un horario de clase, se comprueba que la sala (o las calles) **no estén ocupadas** a esa hora por otra clase ([RN-13](#5-reglas-de-negocio)).

---

## 8. Modelo de datos

### Diagrama

```mermaid
erDiagram
    INSTALACIONES ||--o{ HORARIOS_APERTURA : "abre en"
    INSTALACIONES ||--o{ ESPACIOS : "tiene"
    ACTIVIDADES ||--o{ ACTIVIDAD_ESPACIOS : "se puede hacer en"
    ESPACIOS ||--o{ ACTIVIDAD_ESPACIOS : "admite"
    ACTIVIDADES ||--o{ HORARIOS_CLASES : "se imparte en"
    HORARIOS_CLASES ||--o{ HORARIO_CLASE_ESPACIOS : "ocupa"
    ESPACIOS ||--o{ HORARIO_CLASE_ESPACIOS : "ocupado por"
    ACTIVIDADES ||--o{ FRANJAS : "se reserva en"
    HORARIOS_CLASES |o--o{ FRANJAS : "genera"
    FRANJAS ||--o{ FRANJA_ESPACIOS : "ocupa"
    ESPACIOS ||--o{ FRANJA_ESPACIOS : "ocupado en"
    FRANJAS ||--o{ RESERVAS : "tiene"

    INSTALACIONES {
        bigint id PK
        varchar nombre
        varchar direccion
    }
    HORARIOS_APERTURA {
        bigint id PK
        bigint instalacion_id FK
        smallint dia_semana
        time hora_apertura
        time hora_cierre
    }
    ESPACIOS {
        bigint id PK
        bigint instalacion_id FK
        varchar nombre
        varchar tipo
        boolean activo
    }
    ACTIVIDADES {
        bigint id PK
        varchar nombre
        varchar descripcion
        varchar tipo
        int aforo_maximo
        numeric precio
    }
    ACTIVIDAD_ESPACIOS {
        bigint actividad_id PK
        bigint espacio_id PK
    }
    HORARIOS_CLASES {
        bigint id PK
        bigint actividad_id FK
        smallint dia_semana
        time hora_inicio
        bigint monitor_id
        boolean activo
    }
    HORARIO_CLASE_ESPACIOS {
        bigint horario_clase_id PK
        bigint espacio_id PK
    }
    FRANJAS {
        bigint id PK
        bigint actividad_id FK
        bigint horario_clase_id FK
        timestamp inicio
        timestamp fin
        int aforo_maximo
        int plazas_ocupadas
        numeric precio
        bigint monitor_id
        varchar estado
        bigint version
    }
    FRANJA_ESPACIOS {
        bigint franja_id PK
        bigint espacio_id PK
        timestamp inicio
    }
    RESERVAS {
        bigint id PK
        bigint usuario_id
        bigint franja_id FK
        uuid codigo
        varchar estado
        numeric importe
        timestamp fecha_reserva
        timestamp fecha_limite_pago
        timestamp fecha_cancelacion
        varchar referencia_pago
    }
    PENALIZACIONES {
        bigint id PK
        bigint usuario_id
        date fecha_inicio
        date fecha_fin
        varchar motivo
    }
    DIAS_CIERRE {
        bigint id PK
        date fecha
        varchar motivo
    }
```

### Tablas

#### `instalaciones`
El centro deportivo.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `nombre` | `VARCHAR(100)` | `NOT NULL`, `UNIQUE` |
| `direccion` | `VARCHAR(200)` | |

#### `horarios_apertura`
El horario de cada instalación, por día de la semana. Al estar en una tabla (y no fijo en el código), cada instalación puede tener el suyo.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `instalacion_id` | `BIGINT` | `NOT NULL`, FK → `instalaciones` |
| `dia_semana` | `SMALLINT` | `NOT NULL`, de 1 (lunes) a 7 (domingo) |
| `hora_apertura` | `TIME` | `NOT NULL`, en punto |
| `hora_cierre` | `TIME` | `NOT NULL`, en punto y posterior a la apertura |
| | | `UNIQUE (instalacion_id, dia_semana)` |

#### `espacios`
Lo que hay dentro de una instalación: calles, pistas y salas.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `instalacion_id` | `BIGINT` | `NOT NULL`, FK → `instalaciones` |
| `nombre` | `VARCHAR(100)` | `NOT NULL` (por ejemplo, "Piscina - Calle 3") |
| `tipo` | `VARCHAR(30)` | `NOT NULL`: `CALLE_PISCINA`, `CALLE_ATLETISMO`, `PISTA_PADEL`, `SALA` |
| `activo` | `BOOLEAN` | `NOT NULL`, por defecto `true` (permite cerrar un espacio por mantenimiento) |
| | | `UNIQUE (instalacion_id, nombre)` |

#### `actividades`
Lo que se puede hacer en el centro.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `nombre` | `VARCHAR(100)` | `NOT NULL`, `UNIQUE` |
| `descripcion` | `VARCHAR(500)` | |
| `tipo` | `VARCHAR(20)` | `NOT NULL`: `CLASE`, `USO_LIBRE`, `ALQUILER` |
| `aforo_maximo` | `INTEGER` | `NOT NULL`, mayor que 0. Aforo **por defecto** de sus franjas |
| `precio` | `NUMERIC(8,2)` | Precio de cada reserva. `NULL` en las clases (incluidas en la cuota) |

#### `actividad_espacios` — tabla intermedia N:M pura
Qué actividades se pueden hacer en qué espacios (el yoga, en la Sala cuerpo y mente; el pádel, en las 4 pistas...).

| Columna | Tipo | Restricciones |
|---|---|---|
| `actividad_id` | `BIGINT` | FK → `actividades` |
| `espacio_id` | `BIGINT` | FK → `espacios` |
| | | Clave primaria compuesta `(actividad_id, espacio_id)` |

#### `horarios_clases`
El horario semanal fijo de las clases, que define el administrador.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `actividad_id` | `BIGINT` | `NOT NULL`, FK → `actividades` (de tipo `CLASE`) |
| `dia_semana` | `SMALLINT` | `NOT NULL`, de 1 a 7 |
| `hora_inicio` | `TIME` | `NOT NULL`, en punto |
| `monitor_id` | `BIGINT` | `NOT NULL`. Id del monitor en el `servicio-usuarios` (sin FK, ver nota) |
| `activo` | `BOOLEAN` | `NOT NULL`, por defecto `true` |

#### `horario_clase_espacios` — tabla intermedia N:M pura
Qué espacios ocupa cada clase. Casi siempre es una sala, pero el aquagym ocupa **dos calles** de la piscina.

| Columna | Tipo | Restricciones |
|---|---|---|
| `horario_clase_id` | `BIGINT` | FK → `horarios_clases` |
| `espacio_id` | `BIGINT` | FK → `espacios` |
| | | Clave primaria compuesta `(horario_clase_id, espacio_id)` |

#### `franjas`
Cada hueco de una hora que se puede reservar.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `actividad_id` | `BIGINT` | `NOT NULL`, FK → `actividades` |
| `horario_clase_id` | `BIGINT` | FK → `horarios_clases`. Solo en las clases; `NULL` en uso libre y alquiler |
| `inicio` | `TIMESTAMP` | `NOT NULL`, en punto |
| `fin` | `TIMESTAMP` | `NOT NULL`, exactamente una hora después del inicio |
| `aforo_maximo` | `INTEGER` | `NOT NULL`, mayor que 0 (se copia de la actividad al crear la franja) |
| `plazas_ocupadas` | `INTEGER` | `NOT NULL`, por defecto 0, nunca mayor que el aforo |
| `precio` | `NUMERIC(8,2)` | Se copia de la actividad. Así, si el precio cambia, las franjas ya creadas mantienen el suyo |
| `monitor_id` | `BIGINT` | Solo en las clases (sin FK) |
| `estado` | `VARCHAR(20)` | `NOT NULL`: `ABIERTA` o `CANCELADA` |
| `version` | `BIGINT` | `NOT NULL`. Control de concurrencia (ver nota) |

#### `franja_espacios` — tabla intermedia N:M
Qué espacios ocupa cada franja. Lleva una copia de `inicio` para que la base de datos pueda **garantizar la regla RN-13**.

| Columna | Tipo | Restricciones |
|---|---|---|
| `franja_id` | `BIGINT` | FK → `franjas` |
| `espacio_id` | `BIGINT` | FK → `espacios` |
| `inicio` | `TIMESTAMP` | `NOT NULL`, el mismo que el de la franja |
| | | Clave primaria compuesta `(franja_id, espacio_id)` |
| | | **`UNIQUE (espacio_id, inicio)`**: un espacio no puede estar en dos franjas a la misma hora |

#### `reservas` — tabla intermedia N:M con datos propios
Qué usuario ha reservado qué franja, y en qué estado está la reserva.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `usuario_id` | `BIGINT` | `NOT NULL`. Id del usuario en el `servicio-usuarios` (sin FK) |
| `franja_id` | `BIGINT` | `NOT NULL`, FK → `franjas` |
| `codigo` | `UUID` | `NOT NULL`, `UNIQUE`. Irá dentro del código QR |
| `estado` | `VARCHAR(20)` | `NOT NULL`: `PENDIENTE_PAGO`, `CONFIRMADA`, `CANCELADA`, `ASISTIDA`, `NO_PRESENTADO` |
| `importe` | `NUMERIC(8,2)` | `NOT NULL`, por defecto 0 (0 en las clases) |
| `fecha_reserva` | `TIMESTAMP` | `NOT NULL` |
| `fecha_limite_pago` | `TIMESTAMP` | Solo en `PENDIENTE_PAGO` (fecha de la reserva + 10 minutos) |
| `fecha_cancelacion` | `TIMESTAMP` | Solo si se cancela |
| `referencia_pago` | `VARCHAR(100)` | Identificador del pago en Stripe (fase 5) |
| | | Índice único **parcial**: un usuario no puede tener dos reservas activas en la misma franja (las canceladas no cuentan) |

#### `penalizaciones`
Periodos en los que un socio no puede reservar clases.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `usuario_id` | `BIGINT` | `NOT NULL` (sin FK) |
| `fecha_inicio` | `DATE` | `NOT NULL` |
| `fecha_fin` | `DATE` | `NOT NULL` (fecha de inicio + 7 días) |
| `motivo` | `VARCHAR(200)` | `NOT NULL` (por ejemplo, "2 faltas a clases en 30 días") |

#### `dias_cierre`
Días en los que el centro está cerrado. Los gestiona el administrador.

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `fecha` | `DATE` | `NOT NULL`, `UNIQUE` (no puede haber dos cierres el mismo día) |
| `motivo` | `VARCHAR(200)` | `NOT NULL` (por ejemplo, "Festivo nacional: Navidad" o "Mantenimiento") |

### Notas del diseño

- **`usuario_id` y `monitor_id` no tienen clave foránea.** Los usuarios están en **otra base de datos** (la del `servicio-usuarios`), y una base de datos no puede apuntar a otra. El servicio sabe quién es el usuario gracias al **token JWT**.
- **Concurrencia (`version` en `franjas`):** si dos usuarios intentan reservar la **última plaza** a la vez, los dos leerían `plazas_ocupadas = aforo - 1`. Con **bloqueo optimista** (`@Version` de JPA), solo se guarda el primero; el segundo recibe un error y se le informa de que la franja se ha llenado. El campo `version` va en la **franja** porque es el recurso que se disputan.
- **`plazas_ocupadas` como contador** (en lugar de contar las reservas cada vez): consultar el aforo es muy rápido, y junto con `version` permite detectar las reservas simultáneas.
- **El precio se copia en la franja y el importe en la reserva:** si el centro sube los precios, las franjas ya creadas y las reservas ya pagadas no cambian.
- **Reglas que garantiza la propia base de datos**, además del código: nombre único de cada espacio dentro de su instalación, un espacio sin dos usos a la misma hora (`franja_espacios`) y un usuario sin dos reservas activas en la misma franja. Es la **última línea de defensa** si algo fallara en el service.

---

## 9. Relación con los otros microservicios

| Servicio | Relación |
|---|---|
| `servicio-usuarios` | Emite el **token JWT**. El `servicio-reservas` lo valida con la misma clave y saca de él el `usuarioId` y los roles. No hace llamadas al `servicio-usuarios`. |
| `servicio-notificaciones` (fase 4) | Recibe por **Kafka** los eventos `ReservaConfirmada`, `ReservaCancelada` y `ClaseCancelada`, y envía los correos (con el código QR en las confirmaciones). |
| `servicio-pagos` (fase 5) | Gestiona las **cuotas mensuales** y los **pagos con Stripe**. Avisa al `servicio-reservas` cuando un pago se completa, para pasar la reserva a `CONFIRMADA`. |

**Roles:**

| Rol | Qué puede hacer en este servicio |
|---|---|
| `ROLE_USER` | Consultar el catálogo y las franjas, reservar, cancelar y ver sus reservas |
| `ROLE_MONITOR` | Ver sus clases y los inscritos, y marcar la asistencia |
| `ROLE_ADMIN` | Gestionar el catálogo, los horarios y las clases, y cancelar franjas |

---

## 10. API prevista

Primera propuesta; se irá ajustando durante el desarrollo.

| Método | Endpoint | Acceso | Para qué |
|---|---|---|---|
| `GET` | `/api/actividades` | 🔑 Con token | Listar las actividades |
| `GET` | `/api/franjas?actividadId=&fecha=` | 🔑 Con token | Ver las franjas de una actividad en un día, con sus plazas libres |
| `POST` | `/api/reservas` | 🔑 `ROLE_USER` | Reservar una franja |
| `GET` | `/api/reservas/mias` | 🔑 `ROLE_USER` | Ver mis reservas |
| `DELETE` | `/api/reservas/{id}` | 🔑 `ROLE_USER` | Cancelar una reserva mía |
| `POST` | `/api/reservas/{id}/pago-simulado` | 🔑 `ROLE_USER` | Confirmar el pago (solo hasta la fase 5) |
| `GET` | `/api/monitor/clases` | 🔑 `ROLE_MONITOR` | Ver mis próximas clases |
| `GET` | `/api/monitor/franjas/{id}/inscritos` | 🔑 `ROLE_MONITOR` | Ver los inscritos de una clase |
| `POST` | `/api/monitor/asistencia/{codigo}` | 🔑 `ROLE_MONITOR` | Marcar la asistencia con el código de la reserva (el del QR) |
| `POST` | `/api/admin/horarios-clases` | 🔑 `ROLE_ADMIN` | Crear un horario semanal de clase |
| `POST` | `/api/admin/franjas/{id}/cancelar` | 🔑 `ROLE_ADMIN` | Cancelar una franja (y todas sus reservas) |
| `GET` | `/api/admin/dias-cierre` | 🔑 `ROLE_ADMIN` | Ver los días de cierre |
| `POST` | `/api/admin/dias-cierre` | 🔑 `ROLE_ADMIN` | Añadir un día de cierre (cancela las reservas que ya hubiera) |
| `DELETE` | `/api/admin/dias-cierre/{id}` | 🔑 `ROLE_ADMIN` | Quitar un día de cierre |

---

## 11. Fuera del alcance de esta fase

| Qué | Cuándo |
|---|---|
| Correos de confirmación con código QR | Fase 4 (`servicio-notificaciones` y Kafka) |
| Pagos reales con Stripe, cuotas mensuales y devoluciones | Fase 5 (`servicio-pagos`) |
| Una segunda instalación | Más adelante, para demostrar que el modelo lo admite |
| Horario reducido en días especiales (por ejemplo, el 24 y el 31 de diciembre, solo por la mañana) | Idea para más adelante |
| Cerrar un solo espacio en un día concreto (por ejemplo, la piscina por mantenimiento) | Idea para más adelante. De momento, con el campo `activo` de `espacios` |
| ~~Lista de espera~~ | Descartada |
