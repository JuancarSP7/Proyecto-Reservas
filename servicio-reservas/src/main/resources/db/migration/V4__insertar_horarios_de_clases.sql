-- =====================================================================
--  V4: HORARIO SEMANAL DE LAS CLASES
--
--  Rellena las dos tablas de horarios que se crearon en la V3:
--    · horarios_clases        → qué clase, qué día, a qué hora y con qué monitor
--    · horario_clase_espacios → en qué sala (o calles) se da cada clase
--
--  Con este horario, la tarea programada (que haremos más adelante) creará
--  cada noche las franjas de las clases del día siguiente.
--
--  Días de la semana: del 1 (lunes) al 7 (domingo), igual que en
--  horarios_apertura y que el DayOfWeek de Java (getValue()).
--
--  Monitores: son los ids de los usuarios de prueba que crea el
--  servicio-usuarios en el perfil dev (db/datos-dev/R__datos_de_prueba.sql):
--    1001 Carlos → Boxeo, Body combat
--    1002 Laura  → Yoga, Pilates, Estiramientos
--    1003 David  → Ciclo indoor, Body pump, Entrenamiento funcional (HIIT)
--    1004 Marta  → Aerobic, GAP, Zumba, Aquagym
--  monitor_id no tiene clave foránea porque los usuarios están en otra base
--  de datos (usuarios_db). Por eso esta migración NO puede comprobar que esos
--  monitores existen: eso lo comprobará el servicio cuando el administrador
--  cree horarios desde la API.
--
--  CÓMO ESTÁ ORGANIZADO EL SCRIPT
--    1. Se escribe el horario en una tabla TEMPORAL (horario_propuesto).
--    2. ANTES de insertar nada, se comprueba que todas las actividades
--       existen y son clases (sin importar mayúsculas ni espacios de más).
--    3. Se insertan los horarios y los espacios que ocupa cada clase.
--    4. DESPUÉS de insertar, se comprueban las reglas del horario:
--         · todas las filas se han insertado
--         · todas las clases tienen al menos un espacio
--         · están dentro del horario de apertura (RN-14)
--         · no hay dos clases en el mismo espacio a la misma hora (RN-13)
--         · ningún monitor tiene dos clases a la vez
--    5. Se borra la tabla temporal.
--
--  Si CUALQUIER comprobación falla, se lanza un error (RAISE EXCEPTION).
--  Flyway ejecuta cada migración dentro de una transacción, así que
--  PostgreSQL deshace TODO lo que hizo la V4 y Flyway no la marca como
--  aplicada: se corrige el script y se vuelve a arrancar la aplicación.
--  Es importante, porque una migración ya aplicada no se puede modificar.
-- =====================================================================


-- ---------------------------------------------------------------------
--  1. El horario propuesto, en una tabla temporal
-- ---------------------------------------------------------------------
-- CREATE TEMPORARY TABLE → crea una tabla que solo existe durante esta
-- conexión y que nadie más ve. La usamos como "borrador" para poder
-- revisar los datos ANTES de pasarlos a las tablas de verdad.
-- La borramos nosotros al final (paso 5) para no dejar nada suelto.
CREATE TEMPORARY TABLE horario_propuesto (
    actividad VARCHAR(100) NOT NULL,   -- nombre de la actividad, como en la tabla actividades
    dia       SMALLINT     NOT NULL,   -- 1 = lunes ... 7 = domingo
    hora      TIME         NOT NULL,   -- hora de inicio (las clases duran una hora)
    monitor   BIGINT       NOT NULL    -- id del monitor en el servicio-usuarios
);

-- La sala de cada clase NO se indica aquí: se copia de actividad_espacios
-- (paso 3.2). Los comentarios de cada bloque solo sirven de orientación.
INSERT INTO horario_propuesto (actividad, dia, hora, monitor) VALUES
    -- Boxeo (Sala de combate) y Body combat (Sala de actividades dirigidas) · Carlos (1001)
    ('Boxeo',                          1, '19:00', 1001),
    ('Boxeo',                          3, '19:00', 1001),
    ('Boxeo',                          5, '19:00', 1001),
    ('Boxeo',                          6, '10:00', 1001),
    ('Body combat',                    2, '19:00', 1001),
    ('Body combat',                    4, '19:00', 1001),
    ('Body combat',                    6, '11:00', 1001),

    -- Sala de ciclo indoor · David (1003)
    ('Ciclo indoor',                   1, '18:00', 1003),
    ('Ciclo indoor',                   2, '09:00', 1003),
    ('Ciclo indoor',                   3, '18:00', 1003),
    ('Ciclo indoor',                   4, '09:00', 1003),
    ('Ciclo indoor',                   5, '18:00', 1003),
    ('Ciclo indoor',                   6, '10:00', 1003),

    -- Sala de actividades dirigidas · David (1003) y Marta (1004);
    -- aquí se da también el Body combat de Carlos (bloque de arriba)
    ('Body pump',                      1, '19:00', 1003),
    ('Body pump',                      3, '19:00', 1003),
    ('Body pump',                      5, '20:00', 1003),
    ('Entrenamiento funcional (HIIT)', 2, '18:00', 1003),
    ('Entrenamiento funcional (HIIT)', 4, '18:00', 1003),
    ('Entrenamiento funcional (HIIT)', 6, '12:00', 1003),
    ('Aerobic',                        1, '10:00', 1004),
    ('Aerobic',                        3, '10:00', 1004),
    ('GAP',                            2, '10:00', 1004),
    ('GAP',                            4, '10:00', 1004),
    ('Zumba',                          1, '20:00', 1004),
    ('Zumba',                          3, '20:00', 1004),
    ('Zumba',                          5, '19:00', 1004),
    ('Zumba',                          6, '13:00', 1004),   -- a las 13:00: a las 11:00 está el Body combat

    -- Piscina, calles 7 y 8 · Marta (1004)
    ('Aquagym',                        1, '11:00', 1004),
    ('Aquagym',                        3, '11:00', 1004),
    ('Aquagym',                        5, '11:00', 1004),
    ('Aquagym',                        7, '11:00', 1004),

    -- Sala cuerpo y mente · Laura (1002)
    ('Yoga',                           1, '09:00', 1002),
    ('Yoga',                           3, '09:00', 1002),
    ('Yoga',                           6, '09:00', 1002),
    ('Yoga',                           7, '10:00', 1002),
    ('Pilates',                        2, '19:00', 1002),
    ('Pilates',                        4, '19:00', 1002),
    ('Pilates',                        5, '10:00', 1002),
    ('Estiramientos',                  1, '20:00', 1002),
    ('Estiramientos',                  3, '20:00', 1002),
    ('Estiramientos',                  5, '09:00', 1002);


-- ---------------------------------------------------------------------
--  2. Comprobación ANTES de insertar: ¿existen todas las actividades?
-- ---------------------------------------------------------------------
-- Comparamos los nombres "normalizados":
--   TRIM(...)  → quita los espacios del principio y del final
--   LOWER(...) → lo pasa todo a minúsculas
-- Así, 'body pump', 'Body Pump' o ' Body pump ' encuentran la actividad
-- 'Body pump'. Usamos la misma normalización en el INSERT del paso 3.
--
-- Lo que NO se puede arreglar solo es una errata real ('Boxoe') o una
-- tilde distinta ('Aeróbic' frente a 'Aerobic'): esas actividades no se
-- encuentran, y entonces el script se para y dice CUÁLES son.
--
-- NOT EXISTS → se queda con las filas del borrador que NO tienen una
-- actividad de tipo CLASE con ese nombre.
-- string_agg(DISTINCT ...) → junta en un solo texto los nombres que fallan,
-- sin repetirlos, para mostrarlos en el mensaje de error.
DO $$
DECLARE
    no_encontradas TEXT;
BEGIN
    SELECT string_agg(DISTINCT '"' || hp.actividad || '"', ', ')
    INTO no_encontradas
    FROM horario_propuesto hp
    WHERE NOT EXISTS (
        SELECT 1
        FROM actividades a
        WHERE LOWER(TRIM(a.nombre)) = LOWER(TRIM(hp.actividad))
          AND a.tipo = 'CLASE'
    );

    -- Si no falla ninguna, string_agg devuelve NULL
    IF no_encontradas IS NOT NULL THEN
        RAISE EXCEPTION 'Estas actividades no existen o no son de tipo CLASE: %', no_encontradas;
    END IF;
END $$;


-- ---------------------------------------------------------------------
--  3. Insertar los horarios y sus espacios
-- ---------------------------------------------------------------------
-- 3.1. Horarios: unimos el borrador con actividades por el nombre
-- normalizado para obtener el id de cada actividad. Así no escribimos ids
-- a mano, que dependen del orden en que se insertaron las actividades.
-- activo no se indica → toma su valor por defecto (TRUE).
INSERT INTO horarios_clases (actividad_id, dia_semana, hora_inicio, monitor_id)
SELECT a.id, hp.dia, hp.hora, hp.monitor
FROM horario_propuesto hp
JOIN actividades a ON LOWER(TRIM(a.nombre)) = LOWER(TRIM(hp.actividad))
                  AND a.tipo = 'CLASE';

-- 3.2. Espacios de cada clase: no los escribimos a mano, los copiamos de
-- actividad_espacios (V2), donde ya está dicho dónde se da cada actividad.
-- Para cada horario se insertan todos los espacios de su actividad:
--   · casi todas las clases → una fila (su sala)
--   · el aquagym           → dos filas (las calles 7 y 8)
INSERT INTO horario_clase_espacios (horario_clase_id, espacio_id)
SELECT hc.id, ae.espacio_id
FROM horarios_clases hc
JOIN actividad_espacios ae ON ae.actividad_id = hc.actividad_id;


-- ---------------------------------------------------------------------
--  4. Comprobaciones DESPUÉS de insertar: ¿el horario cumple las reglas?
-- ---------------------------------------------------------------------
-- En cada comprobación buscamos las filas que INCUMPLEN la regla. Si hay
-- alguna, lanzamos un error que dice exactamente dónde está el problema.
DO $$
DECLARE
    esperados INTEGER;
    insertados INTEGER;
    problemas TEXT;
BEGIN
    -- 4.1. ¿Se han insertado todas las filas del borrador?
    -- (Por ejemplo, si hubiera dos actividades cuyo nombre solo se
    -- diferencia en mayúsculas, el JOIN duplicaría filas.)
    SELECT COUNT(*) INTO esperados  FROM horario_propuesto;
    SELECT COUNT(*) INTO insertados FROM horarios_clases;

    IF insertados <> esperados THEN
        RAISE EXCEPTION 'Se esperaban % horarios de clases y se han insertado %.', esperados, insertados;
    END IF;

    -- 4.2. ¿Todas las clases tienen al menos un espacio?
    -- Si una actividad no tuviera sala en actividad_espacios, su clase
    -- quedaría "en ninguna parte" sin dar error.
    SELECT string_agg(a.nombre || ' (día ' || hc.dia_semana || ', ' || hc.hora_inicio || ')', ', ')
    INTO problemas
    FROM horarios_clases hc
    JOIN actividades a ON a.id = hc.actividad_id
    WHERE NOT EXISTS (
        SELECT 1 FROM horario_clase_espacios hce WHERE hce.horario_clase_id = hc.id
    );

    IF problemas IS NOT NULL THEN
        RAISE EXCEPTION 'Clases sin ningún espacio asignado: %', problemas;
    END IF;

    -- 4.3. ¿Todas las clases están dentro del horario de apertura? (RN-14)
    -- Una clase empieza a hora_inicio y termina una hora después, así que:
    --   hora_inicio >= hora_apertura   y   hora_inicio + 1 hora <= hora_cierre
    -- El horario de apertura es el de la instalación donde está cada espacio.
    -- Si ese día no hay horario de apertura (el centro no abre), también falla.
    SELECT string_agg(DISTINCT a.nombre || ' (día ' || hc.dia_semana || ', ' || hc.hora_inicio || ')', ', ')
    INTO problemas
    FROM horarios_clases hc
    JOIN actividades a              ON a.id = hc.actividad_id
    JOIN horario_clase_espacios hce ON hce.horario_clase_id = hc.id
    JOIN espacios e                 ON e.id = hce.espacio_id
    WHERE NOT EXISTS (
        SELECT 1
        FROM horarios_apertura ha
        WHERE ha.instalacion_id = e.instalacion_id
          AND ha.dia_semana = hc.dia_semana
          AND hc.hora_inicio >= ha.hora_apertura
          AND hc.hora_inicio + INTERVAL '1 hour' <= ha.hora_cierre
    );

    IF problemas IS NOT NULL THEN
        RAISE EXCEPTION 'Clases fuera del horario de apertura: %', problemas;
    END IF;

    -- 4.4. ¿Algún espacio con dos clases el mismo día a la misma hora? (RN-13)
    -- Agrupamos por espacio, día y hora; HAVING COUNT(*) > 1 se queda con
    -- los grupos que tienen más de una clase, es decir, con los choques.
    -- (HAVING es como un WHERE, pero se aplica DESPUÉS de agrupar.)
    -- También detecta una fila repetida por error en el borrador.
    SELECT string_agg(choque, ', ')
    INTO problemas
    FROM (
        SELECT e.nombre || ' (día ' || hc.dia_semana || ', ' || hc.hora_inicio || ')' AS choque
        FROM horarios_clases hc
        JOIN horario_clase_espacios hce ON hce.horario_clase_id = hc.id
        JOIN espacios e                 ON e.id = hce.espacio_id
        GROUP BY e.nombre, hc.dia_semana, hc.hora_inicio
        HAVING COUNT(*) > 1
    ) choques;

    IF problemas IS NOT NULL THEN
        RAISE EXCEPTION 'Espacios con dos clases a la misma hora: %', problemas;
    END IF;

    -- 4.5. ¿Algún monitor con dos clases a la vez?
    SELECT string_agg(choque, ', ')
    INTO problemas
    FROM (
        SELECT 'monitor ' || hc.monitor_id || ' (día ' || hc.dia_semana || ', ' || hc.hora_inicio || ')' AS choque
        FROM horarios_clases hc
        GROUP BY hc.monitor_id, hc.dia_semana, hc.hora_inicio
        HAVING COUNT(*) > 1
    ) choques;

    IF problemas IS NOT NULL THEN
        RAISE EXCEPTION 'Monitores con dos clases a la vez: %', problemas;
    END IF;
END $$;


-- ---------------------------------------------------------------------
--  5. Borrar la tabla temporal
-- ---------------------------------------------------------------------
-- Desaparecería sola al cerrarse la conexión, pero Flyway reutiliza las
-- conexiones, así que la borramos nosotros para no dejarla suelta.
DROP TABLE horario_propuesto;