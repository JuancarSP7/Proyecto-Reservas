# 🏟️ Proyecto Reservas — Gestión de reservas deportivas

Aplicación para reservar **clases deportivas** (boxeo, yoga...) y **espacios** (pistas de pádel, calles de piscina) de un centro deportivo o un ayuntamiento, construida con una **arquitectura de microservicios**.

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot)
![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT-6DB33F?logo=springsecurity)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791?logo=postgresql)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker)
![Swagger](https://img.shields.io/badge/OpenAPI-Swagger%20UI-85EA2D?logo=swagger)
![Tests](https://img.shields.io/badge/tests-25%20en%20verde-brightgreen)
![Estado](https://img.shields.io/badge/estado-en%20desarrollo-yellow)

> 🚧 **Proyecto en desarrollo.** Puedes ver el avance en la [hoja de ruta](#️-hoja-de-ruta).
> 
> ✅ **Fase 1 completada:** `servicio-usuarios` con registro, login con JWT, roles, documentación Swagger y 25 tests.

---

## 📋 Índice

- [Qué hace](#-qué-hace)
- [Arquitectura](#️-arquitectura)
- [Stack tecnológico](#️-stack-tecnológico)
- [Cómo arrancarlo](#-cómo-arrancarlo)
- [API del servicio de usuarios](#-api-del-servicio-de-usuarios)
- [Seguridad](#-seguridad)
- [Tests](#-tests)
- [Estructura del repositorio](#-estructura-del-repositorio)
- [Decisiones técnicas](#-decisiones-técnicas)
- [Hoja de ruta](#️-hoja-de-ruta)
- [Qué estoy aprendiendo](#-qué-estoy-aprendiendo)
- [Autor](#-autor)

---

## ✨ Qué hace

Funcionalidades por tipo de usuario:

| Rol | Puede... |
|---|---|
| 👤 **Socio** (`ROLE_USER`) | Registrarse, iniciar sesión, consultar clases y espacios, reservar, cancelar y ver sus reservas |
| 🧑‍🏫 **Monitor** (`ROLE_MONITOR`) | Ver las sesiones que imparte, la lista de inscritos y validar la asistencia escaneando el código QR de la reserva |
| 🛠️ **Administrador** (`ROLE_ADMIN`) | Gestionar instalaciones, espacios, actividades, franjas horarias y usuarios |

**Reglas de negocio principales:**
- No se puede reservar una franja que ya está llena (aforo máximo).
- Un usuario no puede tener dos reservas que se solapen en el tiempo.
- Solo se puede cancelar hasta un número de horas antes del inicio.
- Al confirmar una reserva, el usuario recibe un **correo electrónico con un código QR** para acceder a la clase o al espacio.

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
    N --> M[📧 Correo con QR]
```

| Servicio | Puerto | Responsabilidad | Estado |
|---|---|---|---|
| `api-gateway` | 8080 | Única entrada, validación del token JWT y enrutado | ⏳ Pendiente |
| `servicio-usuarios` | 8081 | Registro, login con JWT y gestión de roles | ✅ Completado |
| `servicio-reservas` | 8082 | Instalaciones, espacios, actividades, franjas y reservas | ⏳ Pendiente |
| `servicio-notificaciones` | 8083 | Escucha eventos de Kafka y envía correos con código QR | ⏳ Pendiente |

Cada microservicio tiene **su propia base de datos** dentro de un mismo servidor PostgreSQL.

---

## 🛠️ Stack tecnológico

| Categoría | Tecnologías |
|---|---|
| **Backend** | Java 21, Spring Boot 4, Spring Web MVC, Spring Data JPA, Hibernate, Bean Validation, Lombok |
| **Seguridad** | Spring Security 7, OAuth2 Resource Server, JWT (HS256), BCrypt |
| **Base de datos** | PostgreSQL 17, Flyway (migraciones versionadas) |
| **Documentación de la API** | springdoc-openapi (OpenAPI 3 + Swagger UI) |
| **Tests** | JUnit 5, Mockito, AssertJ, MockMvc, Spring Security Test, Testcontainers |
| **Mensajería** | Apache Kafka *(pendiente)* |
| **Frontend** | Angular *(pendiente)* |
| **Contenedores** | Docker, Docker Compose, Kubernetes *(pendiente)* |
| **CI/CD y calidad** | GitHub Actions, SonarQube, Jenkins *(pendiente)* |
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

# 3. Generar una clave secreta para firmar los tokens JWT
#    y pegarla en JWT_SECRETO dentro del fichero .env
openssl rand -base64 32

# 4. Arrancar PostgreSQL (crea automáticamente una base de datos por microservicio)
docker compose up -d

# 5. Arrancar servicio-usuarios (crea sus tablas y roles con Flyway al iniciar)
cd servicio-usuarios
./mvnw spring-boot:run
```

| Recurso | Dirección | Credenciales |
|---|---|---|
| API de usuarios | `http://localhost:8081` | Token JWT (ver [Seguridad](#-seguridad)) |
| Swagger UI | `http://localhost:8081/swagger-ui.html` | Pública |
| Especificación OpenAPI | `http://localhost:8081/v3/api-docs` | Pública |
| PostgreSQL | `localhost:5433` | Las de tu fichero `.env` |

> Si el puerto `5433` está ocupado en tu equipo, cámbialo en `docker-compose.yml` (`"OTRO_PUERTO:5432"`).

---

## 📡 API del servicio de usuarios

La API está documentada con **Swagger UI**, donde se pueden ver y **probar todos los endpoints** desde el navegador. Para los endpoints protegidos: haz login, copia el token y pégalo en el botón **Authorize**.

![Swagger UI del servicio de usuarios](docs/imagenes/swagger.png)

| Método | Endpoint | Acceso | Respuestas |
|---|---|---|---|
| `POST` | `/api/auth/registro` | 🌐 Público | `201` creado · `400` datos no válidos · `409` email ya registrado |
| `POST` | `/api/auth/login` | 🌐 Público | `200` con el token · `400` datos no válidos · `401` credenciales incorrectas |
| `GET` | `/api/usuarios/me` | 🔑 Cualquier usuario con token | `200` sus datos · `401` sin token o token no válido |
| `GET` | `/api/usuarios/{id}` | 🛠️ Solo `ROLE_ADMIN` | `200` · `401` sin token · `403` sin permiso · `404` no existe |

**Todos los errores** siguen el formato estándar **ProblemDetail** ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)), incluidos los 401 y 403 de la capa de seguridad:

```json
{
  "type": "about:blank",
  "title": "Datos no válidos",
  "status": 400,
  "detail": "Los datos enviados no son válidos",
  "errores": {
    "email": "El email no tiene un formato válido",
    "password": "La contraseña debe tener entre 8 y 72 caracteres"
  }
}
```

---

## 🔐 Seguridad

La autenticación es **sin estado** (*stateless*): el servidor no guarda sesiones, y cada petición se identifica con un **token JWT** firmado.

```mermaid
sequenceDiagram
    participant C as Cliente
    participant U as servicio-usuarios
    C->>U: POST /api/auth/login (email + contraseña)
    U->>U: Comprueba la contraseña con BCrypt
    U-->>C: 200 · token JWT (válido 1 hora)
    C->>U: GET /api/usuarios/me<br/>Authorization: Bearer <token>
    U->>U: Verifica la firma, la caducidad y los roles
    U-->>C: 200 · datos del usuario
```

- **Contraseñas** cifradas con **BCrypt**: nunca se guardan ni se devuelven en claro.
- **Token JWT** firmado con **HS256**. Incluye el email (`sub`), el id del usuario y sus **roles**, para que cualquier servicio pueda autorizar sin consultar la base de datos de usuarios.
- **Autorización por rol** en cada endpoint (`permitAll`, `authenticated`, `hasRole("ADMIN")`).
- **401 vs 403:** `401` = *"no sé quién eres"* (falta el token, es falso o ha caducado); `403` = *"sé quién eres, pero no tienes permiso"*.
- El **email** se normaliza (minúsculas y sin espacios) y el login responde igual si el email no existe o si la contraseña es incorrecta, para no revelar qué cuentas están registradas.

---

## 🧪 Tests

**25 tests** organizados por capas: cada tipo de test comprueba una parte concreta, con la herramienta adecuada.

| Tipo | Clase | Tests | Qué comprueba | Herramientas |
|---|---|---|---|---|
| Unitario | `UsuarioServiceImplTest` | 7 | Reglas de negocio: email normalizado, contraseña cifrada, rol por defecto, errores | JUnit 5, Mockito, AssertJ |
| Capa web | `AuthControllerTest` | 6 | Registro y login: códigos HTTP, validaciones y JSON de respuesta | `@WebMvcTest`, MockMvc |
| Capa web + seguridad | `UsuarioControllerTest` | 5 | Acceso por rol con JWT: 401, 403, 200 y 404 | `@WebMvcTest`, Spring Security Test |
| Integración (datos) | `UsuarioRepositoryTest` | 6 | Consultas reales, tabla intermedia N:M, restricción `UNIQUE` y migraciones de Flyway | `@DataJpaTest`, Testcontainers |
| Integración (completa) | `ServicioUsuariosApplicationTests` | 1 | La aplicación completa arranca con un PostgreSQL real | `@SpringBootTest`, Testcontainers |

Para ejecutarlos (con **Docker Desktop abierto**, porque los tests de integración arrancan un PostgreSQL temporal con Testcontainers):

```bash
cd servicio-usuarios
./mvnw test
```

> Los tests **no necesitan** el fichero `.env` ni la base de datos de desarrollo: usan su propio perfil `test` y una base de datos de usar y tirar.

---

## 📁 Estructura del repositorio

```
proyecto-reservas/
├── servicio-usuarios/              # Microservicio de usuarios (Spring Boot)
│   └── src/
│       ├── main/
│       │   ├── java/com/portfolio/usuarios/
│       │   │   ├── config/         # Seguridad (reglas, JWT), propiedades y OpenAPI
│       │   │   ├── controller/     # Endpoints REST (auth y usuarios)
│       │   │   ├── dto/            # Datos que entran y salen de la API (records)
│       │   │   ├── entity/         # Entidades JPA (Usuario, Rol)
│       │   │   ├── exception/      # Excepciones de negocio y manejador global (ProblemDetail)
│       │   │   ├── mapper/         # Conversión entidad ↔ DTO
│       │   │   ├── repository/     # Acceso a la base de datos
│       │   │   ├── security/       # Generación de tokens, carga de usuarios y errores 401/403
│       │   │   └── service/        # Interfaces de negocio
│       │   │       └── impl/       # Implementaciones
│       │   └── resources/
│       │       ├── db/migration/   # Migraciones de Flyway (V1...)
│       │       └── application*.properties
│       └── test/                   # Tests unitarios, de capa web y de integración
├── docker/
│   └── postgres/init/              # Script que crea una base de datos por microservicio
├── docs/imagenes/                  # Capturas para la documentación
├── docker-compose.yml              # Contenedores del sistema
└── .env.example                    # Plantilla de variables de entorno
```

---

## 🧠 Decisiones técnicas

**Arquitectura**
- **Microservicios con una base de datos cada uno.** Ningún servicio accede a la base de datos de otro; se comunican por API o por eventos. Así cada uno se puede desplegar y escalar por separado.
- **Catálogo y reservas en el mismo servicio.** Para comprobar el aforo hacen falta los dos a la vez; separarlos obligaría a coordinar dos bases de datos en cada reserva.
- **Notificaciones asíncronas con Kafka.** Si el servidor de correo falla, la reserva se realiza igualmente y el correo se envía cuando vuelve a estar disponible.

**Datos**
- **Migraciones con Flyway.** La estructura de la base de datos está versionada en scripts SQL y se crea sola en cualquier entorno. Hibernate solo **valida** (`ddl-auto=validate`) que las entidades coinciden con las tablas.
- **Modelo de datos con relaciones N:M.** `usuario_roles` (N:M pura) y `reservas` (N:M con datos propios: fecha y estado).
- **Credenciales en variables de entorno.** El fichero `.env` no se sube al repositorio; `.env.example` sirve de plantilla.

**Código**
- **Capas `service` + `service/impl` + `mapper`.** El controller depende de interfaces, y la conversión entre entidades y DTOs está separada de la lógica de negocio. Las entidades nunca salen de la capa de servicio.
- **DTOs como `record`.** Son inmutables y llevan las validaciones (`@NotBlank`, `@Email`, `@Size`); la contraseña nunca forma parte de una respuesta.

**Seguridad**
- **JWT sin estado con los roles dentro del token.** Así el resto de microservicios (y el gateway) pueden autorizar sin consultar la base de datos de usuarios.
- **Firma HS256 con clave simétrica**, suficiente mientras un solo servicio firma los tokens. Está prevista la migración a **RSA** (clave pública/privada) cuando otros servicios necesiten validarlos.
- **Solo roles en el claim `roles`.** Spring Security 7 añade autoridades de autenticación multifactor (como `FACTOR_PASSWORD`); se filtran para que el token contenga únicamente roles.
- **Un único punto para los errores.** Los 401/403 de la cadena de filtros se reenvían al mismo `@RestControllerAdvice` que el resto de errores, para que **toda** la API responda con el mismo formato ProblemDetail.

**Tests**
- **Tests por capas** (unitarios, capa web e integración): cada capa se prueba de forma aislada y los fallos son fáciles de localizar.
- **Testcontainers en lugar de una base de datos en memoria (H2).** Los tests usan el mismo PostgreSQL 17 que el entorno real, así que lo que funciona en los tests funciona en la aplicación. Además, no dependen de la configuración local, por lo que funcionarán igual en CI.

---

## 🗺️ Hoja de ruta

- [x] **Fase 0** — Estructura del repositorio, PostgreSQL en Docker y una base de datos por microservicio
- [x] **Fase 1** — `servicio-usuarios`: registro, login con JWT, roles, Swagger y tests
- [ ] **Fase 2** — `servicio-reservas`: catálogo y reservas con reglas de negocio
- [ ] **Fase 3** — `api-gateway`
- [ ] **Fase 4** — Kafka y `servicio-notificaciones`: correos de confirmación con **código QR** y validación de la asistencia por el monitor
- [ ] **Fase 5** — Dockerfiles y `docker-compose` completo
- [ ] **Fase 6** — CI/CD: GitHub Actions, SonarQube y Jenkins
- [ ] **Fase 7** — Frontend en Angular
- [ ] **Fase 8** — Despliegue en Kubernetes

---

## 📚 Qué estoy aprendiendo

Este proyecto es mi forma de consolidar y ampliar lo que he trabajado como desarrollador backend con Java y Spring Boot. Con él estoy profundizando en:

**Fase 0 — Base del proyecto**
- Diseño de una arquitectura de microservicios y comunicación asíncrona con eventos.
- Migraciones de base de datos versionadas con Flyway.
- Contenedores con Docker (imágenes, contenedores y volúmenes) y gestión de configuración con variables de entorno.

**Fase 1 — Servicio de usuarios**
- **Spring Security 7 con JWT:** autenticación sin estado, generación y validación de tokens y autorización por roles.
- **Inspeccionar mi propio trabajo:** al revisar el token con [jwt.io](https://jwt.io) descubrí que Spring Security 7 añadía la autoridad `FACTOR_PASSWORD` junto a los roles, y la filtré.
- **Errores coherentes en toda la API:** cómo llevar los errores de la cadena de filtros de seguridad al mismo manejador que el resto, con ProblemDetail.
- **Documentar una API con OpenAPI/Swagger**, incluido el esquema de seguridad Bearer.
- **Testing por capas:** cuándo usar un test unitario con mocks, `@WebMvcTest` o un test de integración con Testcontainers, y la estructura *Given / When / Then*.
- **Novedades de Spring Boot 4:** starters de test por módulo, `@MockitoBean` en lugar de `@MockBean`, nuevos paquetes de las anotaciones de test y Testcontainers 2.
- **Detalles del ecosistema Java:** cargar el agente de Mockito desde el arranque para eliminar los avisos de Java 21.
- **Git en la terminal:** la zona de preparación (*staging area*) y por qué hay que repetir `git add` si un fichero cambia después de añadirlo.

*(Esta sección se irá ampliando con cada fase.)*

---

## 👤 Autor

**Juan Carlos** — Desarrollador Java / Spring Boot

[![GitHub](https://img.shields.io/badge/GitHub-JuancarSP7-181717?logo=github)](https://github.com/JuancarSP7)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Perfil-0A66C2?logo=linkedin)](https://www.linkedin.com/in/juancarlos-sp-1983-/)