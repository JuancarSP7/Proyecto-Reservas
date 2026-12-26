-- =====================================================================
--  V3: tablas de HORARIOS DE CLASES, DÍAS DE CIERRE y FRANJAS
--
--  Crea la estructura (no los datos) de:
--    · dias_cierre            → días en los que el centro está cerrado
--    · horarios_clases        → horario semanal fijo de las clases
--    · horario_clase_espacios → qué espacios ocupa cada clase (N:M)
--    · franjas                → cada hueco de una hora que se puede reservar
--    · franja_espacios        → qué espacios ocupa cada franja (N:M)
--
--  Los horarios semanales de las clases van en la migración V4.
--  Las franjas NO se insertan en ninguna migración: las genera la aplicación
--  automáticamente cada noche (ver docs/diseno-servicio-reservas.md, apartado 7).
-- =====================================================================


-- ---------------------------------------------------------------------
--  dias_cierre: días en los que el centro está cerrado
-- ---------------------------------------------------------------------
-- Festivos nacionales y locales, obras, averías, elecciones...
-- Los gestiona el administrador. Un día de cierre no se generan franjas (regla RN-15).
CREATE TABLE dias_cierre (
    id      BIGSERIAL    NOT NULL,
    -- DATE = solo la fecha, sin hora (por ejemplo, 2027-12-25)
    fecha   DATE         NOT NULL,
    motivo  VARCHAR(200) NOT NULL,

    CONSTRAINT pk_dias_cierre PRIMARY KEY (id),
    -- No puede haber dos cierres el mismo día
    CONSTRAINT uk_dias_cierre_fecha UNIQUE (fecha)
);


-- ---------------------------------------------------------------------
--  horarios_clases: horario semanal FIJO de las clases
-- ---------------------------------------------------------------------
-- Ejemplo: "Boxeo, los lunes a las 18:00, con el monitor 5".
-- Una fila por cada sesión semanal: si el boxeo es lunes, miércoles y viernes,
-- hay 3 filas. A partir de aquí, la aplicación genera las franjas de cada día.
CREATE TABLE horarios_clases (
    id            BIGSERIAL NOT NULL,
    actividad_id  BIGINT    NOT NULL,
    -- 1 = lunes ... 7 = domingo
    dia_semana    SMALLINT  NOT NULL,
    hora_inicio   TIME      NOT NULL,
    -- Id del monitor en servicio-usuarios. SIN clave foránea: los usuarios están en
    -- OTRA base de datos (usuarios_db), y una base de datos no puede apuntar a otra.
    monitor_id    BIGINT    NOT NULL,
    -- false = horario desactivado (por ejemplo, una clase que se deja de impartir):
    -- ya no se generan sus franjas, pero se conserva el historial.
    activo        BOOLEAN   NOT NULL DEFAULT TRUE,

    CONSTRAINT pk_horarios_clases PRIMARY KEY (id),

    -- Sin ON DELETE CASCADE: no se puede borrar una actividad que tenga horarios.
    CONSTRAINT fk_horarios_clases_actividad
        FOREIGN KEY (actividad_id) REFERENCES actividades (id),

    CONSTRAINT ck_horarios_clases_dia_semana CHECK (dia_semana BETWEEN 1 AND 7),

    -- Las clases empiezan siempre a una hora en punto (regla RN-14)
    CONSTRAINT ck_horarios_clases_en_punto CHECK (
        EXTRACT(MINUTE FROM hora_inicio) = 0 AND EXTRACT(SECOND FROM hora_inicio) = 0)

    -- NOTA: que la actividad sea de tipo CLASE no se puede comprobar con un CHECK,
    -- porque el tipo está en OTRA tabla (actividades). Lo comprobará el service.
);

-- Índice para buscar rápido los horarios de un día de la semana
-- (lo usará la tarea que genera las franjas de mañana).
CREATE INDEX idx_horarios_clases_dia_semana ON horarios_clases (dia_semana);


-- ---------------------------------------------------------------------
--  horario_clase_espacios: tabla intermedia N:M PURA
-- ---------------------------------------------------------------------
-- Qué espacios ocupa cada clase del horario. Casi siempre es una sala,
-- pero el aquagym ocupa DOS calles de la piscina (la 7 y la 8).
CREATE TABLE horario_clase_espacios (
    horario_clase_id  BIGINT NOT NULL,
    espacio_id        BIGINT NOT NULL,

    CONSTRAINT pk_horario_clase_espacios PRIMARY KEY (horario_clase_id, espacio_id),

    -- Si se borra un horario, desaparecen también sus filas aquí
    CONSTRAINT fk_horario_clase_espacios_horario
        FOREIGN KEY (horario_clase_id) REFERENCES horarios_clases (id) ON DELETE CASCADE,
    CONSTRAINT fk_horario_clase_espacios_espacio
        FOREIGN KEY (espacio_id) REFERENCES espacios (id)
);

CREATE INDEX idx_horario_clase_espacios_espacio ON horario_clase_espacios (espacio_id);


-- ---------------------------------------------------------------------
--  franjas: cada hueco de UNA HORA que se puede reservar
-- ---------------------------------------------------------------------
-- Ejemplos:
--   · Natación libre, lunes 2027-01-11 de 10:00 a 11:00 (en la Calle 3), aforo 3
--   · Boxeo, lunes 2027-01-11 de 18:00 a 19:00 (en la Sala de combate), aforo 12
CREATE TABLE franjas (
    id                BIGSERIAL    NOT NULL,
    actividad_id      BIGINT       NOT NULL,
    -- Solo en las clases: de qué horario semanal se generó. NULL en uso libre y alquiler.
    horario_clase_id  BIGINT,
    -- TIMESTAMP = fecha y hora (por ejemplo, 2027-01-11 10:00:00)
    inicio            TIMESTAMP    NOT NULL,
    fin               TIMESTAMP    NOT NULL,
    -- Se COPIA de la actividad al crear la franja
    aforo_maximo      INTEGER      NOT NULL,
    -- Cuántas plazas están ocupadas. Es un contador: se suma 1 al reservar
    -- y se resta 1 al cancelar. Así, saber si hay sitio es inmediato.
    plazas_ocupadas   INTEGER      NOT NULL DEFAULT 0,
    -- Se COPIA de la actividad: si el centro cambia los precios, las franjas
    -- ya creadas mantienen el suyo. NULL en las clases.
    precio            NUMERIC(8,2),
    -- Solo en las clases (sin clave foránea, igual que en horarios_clases)
    monitor_id        BIGINT,
    -- ABIERTA (se puede reservar) o CANCELADA (el centro la ha cancelado)
    estado            VARCHAR(20)  NOT NULL DEFAULT 'ABIERTA',
    -- Control de concurrencia (bloqueo optimista con @Version de JPA).
    -- Cada vez que se modifica la franja, este número sube en 1. Si dos usuarios
    -- intentan reservar la ÚLTIMA plaza a la vez, solo se guarda el primero:
    -- el segundo detecta que la versión ha cambiado y su reserva se rechaza.
    version           BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT pk_franjas PRIMARY KEY (id),

    -- Necesaria para la clave foránea "doble" de franja_espacios (ver más abajo).
    -- El id ya es único por sí solo, así que esta pareja también lo es.
    CONSTRAINT uk_franjas_id_inicio UNIQUE (id, inicio),

    CONSTRAINT fk_franjas_actividad
        FOREIGN KEY (actividad_id) REFERENCES actividades (id),

    -- ON DELETE SET NULL: si se borra un horario de clase, las franjas que ya se
    -- generaron a partir de él se conservan (con sus reservas), y solo pierden
    -- la referencia al horario.
    CONSTRAINT fk_franjas_horario_clase
        FOREIGN KEY (horario_clase_id) REFERENCES horarios_clases (id) ON DELETE SET NULL,

    -- Regla RN-14: la franja empieza EN PUNTO y dura EXACTAMENTE una hora.
    -- date_trunc('hour', inicio) "recorta" los minutos y segundos (10:37 → 10:00):
    -- si el resultado es igual al original, es que ya estaba en punto.
    CONSTRAINT ck_franjas_en_punto CHECK (date_trunc('hour', inicio) = inicio),
    CONSTRAINT ck_franjas_dura_una_hora CHECK (fin = inicio + INTERVAL '1 hour'),

    CONSTRAINT ck_franjas_aforo_positivo CHECK (aforo_maximo > 0),

    -- Nunca puede haber más plazas ocupadas que el aforo, ni un número negativo.
    -- Es la ÚLTIMA línea de defensa de la regla RN-01 (franja llena).
    CONSTRAINT ck_franjas_plazas_ocupadas CHECK (plazas_ocupadas BETWEEN 0 AND aforo_maximo),

    CONSTRAINT ck_franjas_precio_no_negativo CHECK (precio >= 0),

    CONSTRAINT ck_franjas_estado CHECK (estado IN ('ABIERTA', 'CANCELADA'))
);

-- Índice para buscar rápido las franjas de una actividad en un día
-- (la consulta más habitual: "franjas de natación libre de mañana").
CREATE INDEX idx_franjas_actividad_inicio ON franjas (actividad_id, inicio);

-- Índice para buscar rápido todas las franjas de un día (por ejemplo, para
-- cancelarlas si el administrador cierra ese día).
CREATE INDEX idx_franjas_inicio ON franjas (inicio);


-- ---------------------------------------------------------------------
--  franja_espacios: tabla intermedia N:M con una COPIA de "inicio"
-- ---------------------------------------------------------------------
-- Qué espacios ocupa cada franja. Normalmente uno (una calle, una pista, una sala),
-- pero el aquagym ocupa dos calles.
--
-- ¿Por qué guarda también "inicio"? Para que la propia base de datos garantice
-- la regla RN-13: UN ESPACIO NO PUEDE TENER DOS USOS A LA MISMA HORA
-- (ni dos clases en la misma sala, ni el aquagym y la natación libre en la Calle 7).
-- Eso lo consigue el UNIQUE (espacio_id, inicio) de abajo.
CREATE TABLE franja_espacios (
    franja_id   BIGINT    NOT NULL,
    espacio_id  BIGINT    NOT NULL,
    inicio      TIMESTAMP NOT NULL,

    CONSTRAINT pk_franja_espacios PRIMARY KEY (franja_id, espacio_id),

    -- Clave foránea "DOBLE": apunta a la pareja (id, inicio) de franjas.
    -- Así PostgreSQL comprueba que el "inicio" copiado aquí es EXACTAMENTE el de la
    -- franja: si no coincidiera, la pareja no existiría en franjas y daría error.
    --   ON DELETE CASCADE → si se borra la franja, se borran sus filas aquí
    --   ON UPDATE CASCADE → si cambiara el inicio de la franja, se actualiza aquí solo
    CONSTRAINT fk_franja_espacios_franja
        FOREIGN KEY (franja_id, inicio) REFERENCES franjas (id, inicio)
        ON DELETE CASCADE ON UPDATE CASCADE,

    CONSTRAINT fk_franja_espacios_espacio
        FOREIGN KEY (espacio_id) REFERENCES espacios (id),

    -- REGLA RN-13: un espacio no puede estar en dos franjas a la misma hora
    CONSTRAINT uk_franja_espacios_espacio_inicio UNIQUE (espacio_id, inicio)
);