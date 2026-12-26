-- =====================================================================
--  V1: tablas del CATÁLOGO del servicio-reservas
--
--  Crea la estructura (no los datos) de lo que se puede reservar:
--    · instalaciones      → el centro deportivo
--    · horarios_apertura  → a qué hora abre y cierra cada día de la semana
--    · espacios           → calles de la piscina y del atletismo, pistas y salas
--    · actividades        → clases, uso libre y alquiler, con su aforo y su precio
--    · actividad_espacios → qué actividades se pueden hacer en qué espacios (N:M)
--
--  Los datos iniciales (el Polideportivo Municipal, sus espacios y actividades)
--  van en la migración V2. Separar estructura y datos permite cambiar unos sin
--  tocar la otra.
--
--  Recuerda: una migración que ya se ha aplicado NUNCA se modifica.
--  Si hay que cambiar algo, se crea una migración nueva (V3, V4...).
--
--  Nombres de las restricciones (CONSTRAINT):
--    pk_ = clave primaria, fk_ = clave foránea, uk_ = valor único, ck_ = comprobación.
--  Ponerles nombre hace que los mensajes de error digan QUÉ regla se ha incumplido.
-- =====================================================================


-- ---------------------------------------------------------------------
--  instalaciones: el centro deportivo
-- ---------------------------------------------------------------------
-- De momento solo habrá una (el Polideportivo Municipal), pero la tabla
-- permite tener varias en el futuro sin cambiar el modelo.
CREATE TABLE instalaciones (
    -- BIGSERIAL = número entero grande que PostgreSQL genera solo (1, 2, 3...)
    id         BIGSERIAL    NOT NULL,
    nombre     VARCHAR(100) NOT NULL,
    direccion  VARCHAR(200),

    CONSTRAINT pk_instalaciones PRIMARY KEY (id),
    -- No puede haber dos instalaciones con el mismo nombre
    CONSTRAINT uk_instalaciones_nombre UNIQUE (nombre)
);


-- ---------------------------------------------------------------------
--  horarios_apertura: horario de cada instalación por día de la semana
-- ---------------------------------------------------------------------
-- Una fila por día: lunes de 8:00 a 22:00, sábado de 9:00 a 14:00...
-- Al estar en una tabla (y no fijo en el código), cada instalación puede
-- tener su propio horario y se puede cambiar sin tocar el programa.
CREATE TABLE horarios_apertura (
    id              BIGSERIAL NOT NULL,
    instalacion_id  BIGINT    NOT NULL,
    -- 1 = lunes ... 7 = domingo (el mismo criterio que usa Java en DayOfWeek)
    dia_semana      SMALLINT  NOT NULL,
    -- TIME = solo la hora, sin fecha (por ejemplo, 08:00)
    hora_apertura   TIME      NOT NULL,
    hora_cierre     TIME      NOT NULL,

    CONSTRAINT pk_horarios_apertura PRIMARY KEY (id),

    -- ON DELETE CASCADE: si se borra una instalación, se borran también sus horarios
    -- (un horario no tiene sentido sin su instalación).
    CONSTRAINT fk_horarios_apertura_instalacion
        FOREIGN KEY (instalacion_id) REFERENCES instalaciones (id) ON DELETE CASCADE,

    -- Cada instalación tiene como mucho UN horario por día de la semana
    CONSTRAINT uk_horarios_apertura_instalacion_dia UNIQUE (instalacion_id, dia_semana),

    -- El día tiene que estar entre 1 (lunes) y 7 (domingo)
    CONSTRAINT ck_horarios_apertura_dia_semana CHECK (dia_semana BETWEEN 1 AND 7),

    -- Las franjas duran una hora en punto (regla RN-14), así que el centro
    -- tiene que abrir y cerrar a una hora en punto (minuto 0, segundo 0)
    CONSTRAINT ck_horarios_apertura_en_punto CHECK (
        EXTRACT(MINUTE FROM hora_apertura) = 0 AND EXTRACT(SECOND FROM hora_apertura) = 0 AND
        EXTRACT(MINUTE FROM hora_cierre)   = 0 AND EXTRACT(SECOND FROM hora_cierre)   = 0),

    -- Tiene que cerrar después de abrir
    CONSTRAINT ck_horarios_apertura_cierre_posterior CHECK (hora_cierre > hora_apertura)
);


-- ---------------------------------------------------------------------
--  espacios: lo que hay dentro de una instalación
-- ---------------------------------------------------------------------
-- Cada calle de la piscina, cada calle de la pista de atletismo, cada pista
-- de pádel y cada sala es un espacio distinto, porque se reservan por separado.
CREATE TABLE espacios (
    id              BIGSERIAL    NOT NULL,
    instalacion_id  BIGINT       NOT NULL,
    -- Por ejemplo: "Piscina - Calle 3", "Pista de pádel 2", "Sala de combate"
    nombre          VARCHAR(100) NOT NULL,
    tipo            VARCHAR(30)  NOT NULL,
    -- false = cerrado (por mantenimiento, obras...): no se generan sus franjas
    activo          BOOLEAN      NOT NULL DEFAULT TRUE,

    CONSTRAINT pk_espacios PRIMARY KEY (id),

    -- Sin ON DELETE CASCADE: NO se puede borrar una instalación que tenga espacios.
    -- Es más seguro: borrar un centro entero por error borraría todo lo que depende de él.
    CONSTRAINT fk_espacios_instalacion
        FOREIGN KEY (instalacion_id) REFERENCES instalaciones (id),

    -- Dentro de una misma instalación no puede haber dos espacios con el mismo nombre
    -- (en instalaciones distintas sí: dos polideportivos pueden tener "Sala de combate").
    CONSTRAINT uk_espacios_instalacion_nombre UNIQUE (instalacion_id, nombre),

    -- Solo se admiten estos tipos. En Java serán un enum (TipoEspacio).
    CONSTRAINT ck_espacios_tipo CHECK (tipo IN ('CALLE_PISCINA', 'CALLE_ATLETISMO', 'PISTA_PADEL', 'SALA'))
);


-- ---------------------------------------------------------------------
--  actividades: lo que se puede hacer en el centro
-- ---------------------------------------------------------------------
CREATE TABLE actividades (
    id            BIGSERIAL    NOT NULL,
    nombre        VARCHAR(100) NOT NULL,
    descripcion   VARCHAR(500),
    -- CLASE (con monitor, incluida en la cuota), USO_LIBRE (espacio compartido)
    -- o ALQUILER (espacio entero, como una pista de pádel)
    tipo          VARCHAR(20)  NOT NULL,
    -- Aforo POR DEFECTO de sus franjas: 12 en boxeo, 3 por calle en la piscina...
    aforo_maximo  INTEGER      NOT NULL,
    -- NUMERIC(8,2) = número con 2 decimales exactos (hasta 999.999,99).
    -- Para dinero NUNCA se usan float o double, porque redondean (0,1 + 0,2 ≠ 0,3).
    -- En Java será un BigDecimal.
    precio        NUMERIC(8,2),

    CONSTRAINT pk_actividades PRIMARY KEY (id),
    CONSTRAINT uk_actividades_nombre UNIQUE (nombre),

    -- Solo se admiten estos tipos. En Java serán un enum (TipoActividad).
    CONSTRAINT ck_actividades_tipo CHECK (tipo IN ('CLASE', 'USO_LIBRE', 'ALQUILER')),

    -- El aforo tiene que ser al menos 1
    CONSTRAINT ck_actividades_aforo_positivo CHECK (aforo_maximo > 0),

    -- El precio no puede ser negativo
    CONSTRAINT ck_actividades_precio_no_negativo CHECK (precio >= 0),

    -- Regla del negocio: las CLASES no tienen precio (van incluidas en la cuota),
    -- y el USO LIBRE y el ALQUILER siempre lo tienen (se pagan en cada reserva).
    -- Así la propia base de datos impide, por ejemplo, poner precio a una clase de yoga.
    CONSTRAINT ck_actividades_precio_segun_tipo CHECK (
        (tipo = 'CLASE' AND precio IS NULL) OR
        (tipo <> 'CLASE' AND precio IS NOT NULL))
);


-- ---------------------------------------------------------------------
--  actividad_espacios: tabla intermedia N:M PURA
-- ---------------------------------------------------------------------
-- Qué actividades se pueden hacer en qué espacios:
--   · la natación libre, en las 8 calles de la piscina
--   · el pádel, en las 4 pistas
--   · el yoga, en la Sala cuerpo y mente...
-- Es "pura" porque solo tiene las dos claves foráneas, sin datos propios.
CREATE TABLE actividad_espacios (
    actividad_id  BIGINT NOT NULL,
    espacio_id    BIGINT NOT NULL,

    -- Clave primaria COMPUESTA: la misma pareja actividad-espacio no se puede repetir
    CONSTRAINT pk_actividad_espacios PRIMARY KEY (actividad_id, espacio_id),

    -- ON DELETE CASCADE: si se borra una actividad o un espacio, desaparecen
    -- también sus filas en esta tabla (la relación deja de tener sentido).
    CONSTRAINT fk_actividad_espacios_actividad
        FOREIGN KEY (actividad_id) REFERENCES actividades (id) ON DELETE CASCADE,
    CONSTRAINT fk_actividad_espacios_espacio
        FOREIGN KEY (espacio_id) REFERENCES espacios (id) ON DELETE CASCADE
);

-- Índice para buscar rápido "qué actividades se hacen en este espacio".
-- PostgreSQL NO crea índices automáticamente en las claves foráneas.
-- (Para "qué espacios tiene esta actividad" ya sirve la clave primaria, porque
-- empieza por actividad_id.)
CREATE INDEX idx_actividad_espacios_espacio ON actividad_espacios (espacio_id);