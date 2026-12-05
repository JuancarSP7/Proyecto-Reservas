# 🏟️ Proyecto Reservas — Gestión de reservas deportivas

Aplicación para reservar **clases deportivas** (boxeo, yoga...) y **espacios** (pistas de pádel, calles de piscina) de un centro deportivo o un ayuntamiento, construida con una **arquitectura de microservicios**.

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791?logo=postgresql)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker)
![Estado](https://img.shields.io/badge/estado-en%20desarrollo-yellow)

> 🚧 **Proyecto en desarrollo.** Puedes ver el avance en la [hoja de ruta](#-hoja-de-ruta).

---

## 📋 Índice

- [Qué hace](#-qué-hace)
- [Arquitectura](#-arquitectura)
- [Stack tecnológico](#-stack-tecnológico)
- [Cómo arrancarlo](#-cómo-arrancarlo)
- [Estructura del repositorio](#-estructura-del-repositorio)
- [Decisiones técnicas](#-decisiones-técnicas)
- [Hoja de ruta](#-hoja-de-ruta)
- [Qué estoy aprendiendo](#-qué-estoy-aprendiendo)
- [Autor](#-autor)

---

## ✨ Qué hace

Funcionalidades por tipo de usuario:

| Rol | Puede... |
|---|---|
| 👤 **Socio** (`ROLE_USER`) | Registrarse, iniciar sesión, consultar clases y espacios, reservar, cancelar y ver sus reservas |
| 🧑‍🏫 **Monitor** (`ROLE_MONITOR`) | Ver las sesiones que imparte y la lista de inscritos |
| 🛠️ **Administrador** (`ROLE_ADMIN`) | Gestionar instalaciones, espacios, actividades y franjas horarias |

**Reglas de negocio principales:**
- No se puede reservar una franja que ya está llena (aforo máximo).
- Un usuario no puede tener dos reservas que se solapen en el tiempo.
- Solo se puede cancelar hasta un número de horas antes del inicio.
- Al confirmar o cancelar una reserva, el usuario recibe un **correo electrónico**.

---

## 🏗️ Arquitectura

```mermaid
flowchart TD
    A[🖥️ Angular] --> G[API Gateway<br/>Spring Cloud Gateway]
    G --> U[servicio-usuarios<br/>registro · login · roles]
    G --> R[servicio-reservas<br/>catálogo · reservas]
    U --> UDB[(usuarios_db)]
    R --> RDB[(reservas_db)]
    R -- evento ReservaConfirmada --> K{{Apache Kafka}}
    K --> N[servicio-notificaciones]
    N --> M[📧 Correo]
```

| Servicio | Puerto | Responsabilidad | Estado |
|---|---|---|---|
| `api-gateway` | 8080 | Única entrada, validación del token JWT y enrutado | ⏳ Pendiente |
| `servicio-usuarios` | 8081 | Registro, login con JWT y gestión de roles | 🚧 En desarrollo |
| `servicio-reservas` | 8082 | Instalaciones, espacios, actividades, franjas y reservas | ⏳ Pendiente |
| `servicio-notificaciones` | 8083 | Escucha eventos de Kafka y envía correos | ⏳ Pendiente |

Cada microservicio tiene **su propia base de datos** dentro de un mismo servidor PostgreSQL.

---

## 🛠️ Stack tecnológico

| Categoría | Tecnologías |
|---|---|
| **Backend** | Java 21, Spring Boot 4, Spring Web MVC, Spring Data JPA, Hibernate, Bean Validation, Lombok |
| **Seguridad** | Spring Security, JWT, BCrypt *(en desarrollo)* |
| **Base de datos** | PostgreSQL 17, Flyway (migraciones versionadas) |
| **Mensajería** | Apache Kafka *(pendiente)* |
| **Frontend** | Angular *(pendiente)* |
| **Contenedores** | Docker, Docker Compose, Kubernetes *(pendiente)* |
| **Calidad y CI/CD** | JUnit 5, Mockito, Testcontainers, GitHub Actions, SonarQube, Jenkins *(pendiente)* |
| **Herramientas** | Git, GitHub, IntelliJ IDEA, Postman, DBeaver, Maven |

---

## 🚀 Cómo arrancarlo

> ⚠️ Instrucciones provisionales mientras el proyecto está en desarrollo. Cuando todos los servicios estén en Docker, bastará con `docker compose up`.

**Requisitos:** [Docker Desktop](https://www.docker.com/products/docker-desktop/) y Java 21.

```bash
# 1. Clonar el repositorio
git clone https://github.com/JuancarSP7/Proyecto-Reservas.git
cd Proyecto-Reservas

# 2. Crear tu fichero de variables de entorno a partir de la plantilla
cp .env.example .env

# 3. Arrancar PostgreSQL (crea automáticamente una base de datos por microservicio)
docker compose up -d

# 4. Arrancar servicio-usuarios (crea sus tablas con Flyway al iniciar)
cd servicio-usuarios
./mvnw spring-boot:run
```

El servicio de usuarios queda disponible en `http://localhost:8081`.

| Recurso | Dirección | Credenciales |
|---|---|---|
| PostgreSQL | `localhost:5433` | Las de tu fichero `.env` |

> Si el puerto `5433` está ocupado en tu equipo, cámbialo en `docker-compose.yml` (`"OTRO_PUERTO:5432"`).

---

## 📁 Estructura del repositorio

```
proyecto-reservas/
├── servicio-usuarios/          # Microservicio de usuarios (Spring Boot)
│   └── src/main/java/com/portfolio/usuarios/
│       ├── config/             # Configuración (cifrado de contraseñas)
│       ├── dto/                # Datos que entran y salen de la API
│       ├── entity/             # Entidades JPA (Usuario, Rol)
│       ├── exception/          # Excepciones de negocio
│       ├── mapper/             # Conversión entidad ↔ DTO
│       ├── repository/         # Acceso a la base de datos
│       └── service/            # Interfaces de negocio
│           └── impl/           # Implementaciones
├── docker/
│   └── postgres/init/          # Script que crea una base de datos por microservicio
├── docker-compose.yml          # Contenedores del sistema
└── .env.example                # Plantilla de variables de entorno
```

---

## 🧠 Decisiones técnicas

- **Microservicios con una base de datos cada uno.** Ningún servicio accede a la base de datos de otro; se comunican por API o por eventos. Así cada uno se puede desplegar y escalar por separado.
- **Catálogo y reservas en el mismo servicio.** Para comprobar el aforo hacen falta los dos a la vez; separarlos obligaría a coordinar dos bases de datos en cada reserva.
- **Notificaciones asíncronas con Kafka.** Si el servidor de correo falla, la reserva se realiza igualmente y el correo se envía cuando vuelve a estar disponible.
- **Migraciones con Flyway.** La estructura de la base de datos está versionada en scripts SQL y se crea sola en cualquier entorno.
- **Credenciales en variables de entorno.** El fichero `.env` no se sube al repositorio; `.env.example` sirve de plantilla.
- **Capas `service` + `service/impl` + `mapper`.** El controller depende de interfaces, y la conversión entre entidades y DTOs está separada de la lógica de negocio. Las entidades nunca salen de la capa de servicio.
- **Modelo de datos con relaciones N:M.** `usuario_roles` (N:M pura) y `reservas` (N:M con datos propios: fecha y estado).

---

## 🗺️ Hoja de ruta

- [x] **Fase 0** — Estructura del repositorio, PostgreSQL en Docker y una base de datos por microservicio
- [ ] **Fase 1** — `servicio-usuarios`: registro, login con JWT, roles, Swagger y tests
- [ ] **Fase 2** — `servicio-reservas`: catálogo y reservas con reglas de negocio
- [ ] **Fase 3** — `api-gateway`
- [ ] **Fase 4** — Kafka y `servicio-notificaciones` (correos de confirmación)
- [ ] **Fase 5** — Dockerfiles y `docker-compose` completo
- [ ] **Fase 6** — CI/CD: GitHub Actions, SonarQube y Jenkins
- [ ] **Fase 7** — Frontend en Angular
- [ ] **Fase 8** — Despliegue en Kubernetes

---

## 📚 Qué estoy aprendiendo

Este proyecto es mi forma de consolidar y ampliar lo que he trabajado como desarrollador backend con Java y Spring Boot. Con él estoy profundizando en:

- Diseño de una arquitectura de microservicios y comunicación asíncrona con eventos.
- Migraciones de base de datos versionadas con Flyway.
- Contenedores con Docker y gestión de configuración con variables de entorno.

*(Esta sección se irá ampliando con cada fase.)*

---

## 👤 Autor

**Juan Carlos** — Desarrollador Java / Spring Boot

[![GitHub](https://img.shields.io/badge/GitHub-JuancarSP7-181717?logo=github)](https://github.com/JuancarSP7)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Perfil-0A66C2?logo=linkedin)](https://www.linkedin.com/in/juancarlos-sp-1983-/)