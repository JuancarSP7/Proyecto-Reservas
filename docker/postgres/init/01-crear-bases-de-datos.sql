-- Se ejecuta automáticamente SOLO la primera vez que arranca el contenedor de Postgres
-- (cuando su volumen de datos está vacío).
-- Crea una base de datos para cada microservicio que la necesita.

CREATE DATABASE usuarios_db;
CREATE DATABASE reservas_db;