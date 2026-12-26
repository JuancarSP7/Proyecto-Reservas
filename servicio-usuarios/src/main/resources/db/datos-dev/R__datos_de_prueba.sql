-- =====================================================================
--  DATOS DE PRUEBA, SOLO PARA EL PERFIL "dev"
--
--  Esta carpeta (db/datos-dev) solo la lee Flyway en el perfil dev
--  (ver spring.flyway.locations en application-dev.properties).
--  Por eso estos usuarios NUNCA llegan a producción ni a los tests.
--
--  Es una migración REPETIBLE (empieza por R__, sin número de versión):
--    · se aplica DESPUÉS de todas las migraciones versionadas (V1, V2...)
--    · se vuelve a ejecutar cada vez que cambia su contenido
--  Por eso todo está escrito para poder ejecutarse varias veces sin duplicar
--  nada (ON CONFLICT DO NOTHING).
--
--  Usuarios que crea (todos con la contraseña "secreta123"):
--    1000  admin@mail.com   → administrador
--    1001  carlos@mail.com  → monitor (boxeo, body combat)
--    1002  laura@mail.com   → monitora (yoga, pilates, estiramientos)
--    1003  david@mail.com   → monitor (ciclo indoor, body pump, HIIT)
--    1004  marta@mail.com   → monitora (aerobic, GAP, zumba, aquagym)
--
--  ¿Por qué ids FIJOS (1000-1004)? Porque servicio-reservas guarda el id del
--  monitor en sus horarios de clases (monitor_id), y necesita saberlo de antemano.
--  Empezamos en 1000 para no chocar con los usuarios que se registren con
--  Postman, que reciben ids bajos (1, 2, 3...) de la secuencia de PostgreSQL.
-- =====================================================================


-- ---------------------------------------------------------------------
--  Extensión pgcrypto: funciones de cifrado de PostgreSQL
-- ---------------------------------------------------------------------
-- La usamos para cifrar las contraseñas con BCrypt DENTRO del propio SQL,
-- en lugar de escribir aquí un hash copiado a mano.
-- IF NOT EXISTS → si ya está instalada, no hace nada.
CREATE EXTENSION IF NOT EXISTS pgcrypto;


-- ---------------------------------------------------------------------
--  Usuarios
-- ---------------------------------------------------------------------
-- crypt('secreta123', gen_salt('bf', 10)) → cifra la contraseña con BCrypt
-- ('bf' = Blowfish, el algoritmo de BCrypt) y coste 10, el mismo que usa
-- BCryptPasswordEncoder de Spring. Genera un hash $2a$10$..., que Spring
-- sabe comprobar en el login igual que los que crea él.
--
-- ON CONFLICT DO NOTHING → si el usuario ya existe (porque el script ya se
-- ejecutó antes), no lo inserta otra vez ni da error.
INSERT INTO usuarios (id, nombre, apellidos, email, password, activo, fecha_registro) VALUES
    (1000, 'Administrador', 'del Centro',   'admin@mail.com',  crypt('secreta123', gen_salt('bf', 10)), TRUE, NOW()),
    (1001, 'Carlos',        'Martín Gómez', 'carlos@mail.com', crypt('secreta123', gen_salt('bf', 10)), TRUE, NOW()),
    (1002, 'Laura',         'Sánchez Ruiz', 'laura@mail.com',  crypt('secreta123', gen_salt('bf', 10)), TRUE, NOW()),
    (1003, 'David',         'López Navarro','david@mail.com',  crypt('secreta123', gen_salt('bf', 10)), TRUE, NOW()),
    (1004, 'Marta',         'Díaz Moreno',  'marta@mail.com',  crypt('secreta123', gen_salt('bf', 10)), TRUE, NOW())
ON CONFLICT DO NOTHING;


-- ---------------------------------------------------------------------
--  Roles de cada usuario (tabla intermedia usuario_roles)
-- ---------------------------------------------------------------------
-- Todos tienen ROLE_USER (como cualquier usuario registrado), y además:
--   · el 1000, ROLE_ADMIN
--   · del 1001 al 1004, ROLE_MONITOR
-- Los roles se buscan por su nombre: no escribimos sus id a mano.

-- ROLE_USER para todos
INSERT INTO usuario_roles (usuario_id, rol_id)
SELECT u.id, r.id
FROM usuarios u, roles r
WHERE u.id BETWEEN 1000 AND 1004
  AND r.nombre = 'ROLE_USER'
ON CONFLICT DO NOTHING;

-- ROLE_ADMIN para el administrador
INSERT INTO usuario_roles (usuario_id, rol_id)
SELECT u.id, r.id
FROM usuarios u, roles r
WHERE u.id = 1000
  AND r.nombre = 'ROLE_ADMIN'
ON CONFLICT DO NOTHING;

-- ROLE_MONITOR para los cuatro monitores
INSERT INTO usuario_roles (usuario_id, rol_id)
SELECT u.id, r.id
FROM usuarios u, roles r
WHERE u.id BETWEEN 1001 AND 1004
  AND r.nombre = 'ROLE_MONITOR'
ON CONFLICT DO NOTHING;