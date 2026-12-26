-- =====================================================================
--  V2: datos iniciales del CATÁLOGO del servicio-reservas
--
--  Rellena las tablas creadas en la V1 con el centro definido en el
--  documento de diseño (docs/diseno-servicio-reservas.md):
--    · 1 instalación:  Polideportivo Municipal
--    · 7 horarios:     lunes a viernes de 8:00 a 22:00, fines de semana de 9:00 a 14:00
--    · 24 espacios:    8 calles de piscina, 8 de atletismo, 4 pistas de pádel y 4 salas
--    · 15 actividades: 2 de uso libre, 1 de alquiler y 12 clases
--    · Qué actividad se puede hacer en cada espacio
--
--  Son datos que la aplicación NECESITA para funcionar (sin ellos no habría
--  nada que reservar), por eso van en una migración: cualquiera que arranque
--  el proyecto tendrá el centro listo. Los usuarios de prueba NO van aquí.
--
--  Los id NO se escriben a mano: los genera PostgreSQL. Cuando una fila
--  necesita el id de otra, lo buscamos por su nombre con una subconsulta.
-- =====================================================================


-- ---------------------------------------------------------------------
--  Instalación
-- ---------------------------------------------------------------------
INSERT INTO instalaciones (nombre, direccion)
VALUES ('Polideportivo Municipal', 'Avenida del Deporte, 1');


-- ---------------------------------------------------------------------
--  Horario de apertura (1 = lunes ... 7 = domingo)
-- ---------------------------------------------------------------------
-- INSERT ... SELECT: en lugar de VALUES fijos, inserta el resultado de una consulta.
-- La consulta devuelve una fila por cada día, con el id del polideportivo.
--   CROSS JOIN (VALUES ...) → combina la instalación con cada uno de los días
--                             de la lista, como si fuera una pequeña tabla.
INSERT INTO horarios_apertura (instalacion_id, dia_semana, hora_apertura, hora_cierre)
SELECT i.id, d.dia_semana, d.hora_apertura, d.hora_cierre
FROM instalaciones i
CROSS JOIN (VALUES
    (1, TIME '08:00', TIME '22:00'),   -- lunes
    (2, TIME '08:00', TIME '22:00'),   -- martes
    (3, TIME '08:00', TIME '22:00'),   -- miércoles
    (4, TIME '08:00', TIME '22:00'),   -- jueves
    (5, TIME '08:00', TIME '22:00'),   -- viernes
    (6, TIME '09:00', TIME '14:00'),   -- sábado
    (7, TIME '09:00', TIME '14:00')    -- domingo
) AS d (dia_semana, hora_apertura, hora_cierre)
WHERE i.nombre = 'Polideportivo Municipal';


-- ---------------------------------------------------------------------
--  Espacios
-- ---------------------------------------------------------------------
-- generate_series(1, 8) → genera los números 1, 2, 3 ... 8 (uno por fila).
-- Con ellos creamos las 8 calles de una sola vez: 'Piscina - Calle ' || n
-- (el operador || une textos: 'Piscina - Calle ' || 3 = 'Piscina - Calle 3').
-- No ponemos "activo": la columna tiene DEFAULT TRUE.

-- 8 calles de la piscina
INSERT INTO espacios (instalacion_id, nombre, tipo)
SELECT i.id, 'Piscina - Calle ' || n, 'CALLE_PISCINA'
FROM instalaciones i, generate_series(1, 8) AS n
WHERE i.nombre = 'Polideportivo Municipal';

-- 8 calles de la pista de atletismo
INSERT INTO espacios (instalacion_id, nombre, tipo)
SELECT i.id, 'Atletismo - Calle ' || n, 'CALLE_ATLETISMO'
FROM instalaciones i, generate_series(1, 8) AS n
WHERE i.nombre = 'Polideportivo Municipal';

-- 4 pistas de pádel
INSERT INTO espacios (instalacion_id, nombre, tipo)
SELECT i.id, 'Pista de pádel ' || n, 'PISTA_PADEL'
FROM instalaciones i, generate_series(1, 4) AS n
WHERE i.nombre = 'Polideportivo Municipal';

-- 4 salas para las clases
INSERT INTO espacios (instalacion_id, nombre, tipo)
SELECT i.id, s.nombre, 'SALA'
FROM instalaciones i
CROSS JOIN (VALUES
    ('Sala de combate'),
    ('Sala de ciclo indoor'),
    ('Sala de actividades dirigidas'),
    ('Sala cuerpo y mente')
) AS s (nombre)
WHERE i.nombre = 'Polideportivo Municipal';


-- ---------------------------------------------------------------------
--  Actividades
-- ---------------------------------------------------------------------
-- aforo_maximo → aforo POR DEFECTO de cada franja de la actividad.
-- precio       → solo en USO_LIBRE y ALQUILER (se pagan en cada reserva).
--                En las CLASES es NULL: van incluidas en la cuota mensual.
--                (La restricción ck_actividades_precio_segun_tipo de la V1 lo obliga.)

-- Uso libre y alquiler (se pagan en cada reserva)
INSERT INTO actividades (nombre, descripcion, tipo, aforo_maximo, precio) VALUES
    ('Natación libre',  'Uso libre de una calle de la piscina. Precio por persona y hora.',         'USO_LIBRE', 3, 5.00),
    ('Atletismo libre', 'Uso libre de una calle de la pista de atletismo. Precio por persona y hora.', 'USO_LIBRE', 2, 5.00),
    ('Pádel',           'Alquiler de una pista de pádel completa. Precio por pista y hora.',         'ALQUILER',  1, 20.00);

-- Clases (incluidas en la cuota mensual, solo para socios)
INSERT INTO actividades (nombre, descripcion, tipo, aforo_maximo) VALUES
    ('Boxeo',                          'Técnica de boxeo, saco y preparación física.',                    'CLASE', 12),
    ('Ciclo indoor',                   'Entrenamiento en bicicleta estática al ritmo de la música.',      'CLASE', 20),
    ('Body pump',                      'Entrenamiento de fuerza con barra y discos.',                     'CLASE', 20),
    ('Body combat',                    'Coreografías inspiradas en las artes marciales, sin contacto.',   'CLASE', 25),
    ('Aerobic',                        'Ejercicio cardiovascular con coreografías.',                      'CLASE', 25),
    ('GAP',                            'Trabajo específico de glúteos, abdominales y piernas.',           'CLASE', 25),
    ('Zumba',                          'Baile y ejercicio con ritmos latinos.',                           'CLASE', 25),
    ('Entrenamiento funcional (HIIT)', 'Intervalos de alta intensidad con ejercicios funcionales.',       'CLASE', 15),
    ('Yoga',                           'Posturas, respiración y relajación.',                             'CLASE', 15),
    ('Pilates',                        'Fortalecimiento del core, postura y flexibilidad.',               'CLASE', 15),
    ('Estiramientos',                  'Movilidad y estiramientos suaves.',                               'CLASE', 15),
    ('Aquagym',                        'Ejercicio en el agua. Ocupa dos calles de la piscina.',           'CLASE', 20);


-- ---------------------------------------------------------------------
--  Qué actividad se puede hacer en cada espacio (tabla intermedia N:M)
-- ---------------------------------------------------------------------
-- Cada INSERT ... SELECT une una actividad (buscada por nombre) con todos
-- los espacios que cumplen la condición (por tipo o por nombre).
-- No hace falta escribir ningún id.

-- Natación libre → las 8 calles de la piscina
INSERT INTO actividad_espacios (actividad_id, espacio_id)
SELECT a.id, e.id
FROM actividades a, espacios e
WHERE a.nombre = 'Natación libre' AND e.tipo = 'CALLE_PISCINA';

-- Atletismo libre → las 8 calles de la pista de atletismo
INSERT INTO actividad_espacios (actividad_id, espacio_id)
SELECT a.id, e.id
FROM actividades a, espacios e
WHERE a.nombre = 'Atletismo libre' AND e.tipo = 'CALLE_ATLETISMO';

-- Pádel → las 4 pistas
INSERT INTO actividad_espacios (actividad_id, espacio_id)
SELECT a.id, e.id
FROM actividades a, espacios e
WHERE a.nombre = 'Pádel' AND e.tipo = 'PISTA_PADEL';

-- Clases → su sala correspondiente.
-- La lista (VALUES ...) dice qué sala corresponde a cada clase, y el JOIN
-- busca los id de la actividad y del espacio por su nombre.
INSERT INTO actividad_espacios (actividad_id, espacio_id)
SELECT a.id, e.id
FROM (VALUES
    ('Boxeo',                          'Sala de combate'),
    ('Ciclo indoor',                   'Sala de ciclo indoor'),
    ('Body pump',                      'Sala de actividades dirigidas'),
    ('Body combat',                    'Sala de actividades dirigidas'),
    ('Aerobic',                        'Sala de actividades dirigidas'),
    ('GAP',                            'Sala de actividades dirigidas'),
    ('Zumba',                          'Sala de actividades dirigidas'),
    ('Entrenamiento funcional (HIIT)', 'Sala de actividades dirigidas'),
    ('Yoga',                           'Sala cuerpo y mente'),
    ('Pilates',                        'Sala cuerpo y mente'),
    ('Estiramientos',                  'Sala cuerpo y mente')
) AS c (actividad, sala)
JOIN actividades a ON a.nombre = c.actividad
JOIN espacios    e ON e.nombre = c.sala;

-- Aquagym → las calles 7 y 8 de la piscina.
-- Mientras haya aquagym, esas calles no se podrán reservar para natación libre
-- (regla RN-13). Eso lo controlarán los horarios de clases y las franjas.
INSERT INTO actividad_espacios (actividad_id, espacio_id)
SELECT a.id, e.id
FROM actividades a, espacios e
WHERE a.nombre = 'Aquagym'
  AND e.nombre IN ('Piscina - Calle 7', 'Piscina - Calle 8');