# 📐 Diseño del `servicio-usuarios`

Documento de diseño de la **fase 1**: el microservicio que gestiona el registro, el login y los roles, y que **emite los tokens JWT** que usa el resto de servicios.

> ✅ **Estado:** completado. Este documento describe el servicio **tal como está implementado**.

---

## 📋 Índice

1. [Objetivo del servicio](#1-objetivo-del-servicio)
2. [Roles](#2-roles)
3. [Reglas de negocio](#3-reglas-de-negocio)
4. [Modelo de datos](#4-modelo-de-datos)
5. [Arquitectura por capas](#5-arquitectura-por-capas)
6. [Seguridad y tokens JWT](#6-seguridad-y-tokens-jwt)
7. [API](#7-api)
8. [Errores](#8-errores)
9. [Tests](#9-tests)
10. [Relación con los otros microservicios](#10-relación-con-los-otros-microservicios)
11. [Mejoras previstas](#11-mejoras-previstas)

---

## 1. Objetivo del servicio

- **Registrar** usuarios nuevos.
- **Autenticarlos** (login con email y contraseña) y **emitir un token JWT**.
- **Gestionar sus roles** y proteger los endpoints según el rol.
- Permitir consultar los datos del propio usuario y, a los administradores, los de cualquier usuario.

Es el **único servicio que conoce las contraseñas**. El resto de microservicios solo reciben el token y confían en él porque está firmado.

---

## 2. Roles

| Rol | Quién es | Se asigna... |
|---|---|---|
| `ROLE_USER` | Socio o usuario del centro | **Automáticamente** al registrarse |
| `ROLE_MONITOR` | Monitor que imparte clases | Por el administrador |
| `ROLE_ADMIN` | Administrador del centro | Por el administrador |

Un usuario puede tener **varios roles** a la vez (por ejemplo, `ROLE_USER` y `ROLE_ADMIN`).

> De momento, los roles `ROLE_MONITOR` y `ROLE_ADMIN` se asignan directamente en la base de datos. Los endpoints para gestionarlos están en [mejoras previstas](#11-mejoras-previstas).

---

## 3. Reglas de negocio

| Código | Regla |
|---|---|
| **RU-01** | El **email es único**: no puede haber dos usuarios con el mismo email (→ `409`). Lo comprueba el service y, como última defensa, la restricción `UNIQUE` de la base de datos. |
| **RU-02** | El **email se normaliza** antes de guardarlo: sin espacios y en minúsculas (`" Ana@Mail.com "` → `"ana@mail.com"`). El nombre y los apellidos se guardan sin espacios sobrantes. |
| **RU-03** | La **contraseña se guarda siempre cifrada con BCrypt**. Nunca se guarda ni se devuelve en claro. |
| **RU-04** | Todo usuario nuevo recibe el rol **`ROLE_USER`**. Si ese rol no existiera en la base de datos, sería un fallo de configuración y el registro falla. |
| **RU-05** | Todo usuario nuevo se crea **activo**. Un usuario **desactivado** no puede iniciar sesión (→ `403`). |
| **RU-06** | En el login, el mensaje de error es **el mismo** si el email no existe o si la contraseña es incorrecta. Así nadie puede averiguar qué emails están registrados. |
| **RU-07** | Cada usuario puede consultar **sus propios datos**, que se identifican por el token, nunca por un id en la URL. |
| **RU-08** | Solo un **administrador** puede consultar los datos de **cualquier usuario** por su id. |

### Validaciones de los datos de entrada

| Campo | Registro | Login |
|---|---|---|
| `nombre` | Obligatorio, máximo 100 caracteres | — |
| `apellidos` | Obligatorio, máximo 150 caracteres | — |
| `email` | Obligatorio, formato de email, máximo 150 caracteres | Obligatorio, formato de email |
| `password` | Obligatoria, entre 8 y 72 caracteres (72 es el máximo que admite BCrypt) | Obligatoria |

---

## 4. Modelo de datos

Base de datos: **`usuarios_db`** (PostgreSQL 17). Las tablas las crea **Flyway** con la migración `V1__crear_tablas_usuarios_y_roles.sql`, que también inserta los 3 roles. Hibernate solo **valida** que las entidades coinciden con las tablas (`ddl-auto=validate`).

```mermaid
erDiagram
    USUARIOS ||--o{ USUARIO_ROLES : "tiene"
    ROLES ||--o{ USUARIO_ROLES : "asignado a"

    USUARIOS {
        bigint id PK
        varchar nombre
        varchar apellidos
        varchar email
        varchar password
        boolean activo
        timestamp fecha_registro
    }
    ROLES {
        bigint id PK
        varchar nombre
    }
    USUARIO_ROLES {
        bigint usuario_id PK
        bigint rol_id PK
    }
```

#### `usuarios`

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `nombre` | `VARCHAR(100)` | `NOT NULL` |
| `apellidos` | `VARCHAR(150)` | `NOT NULL` |
| `email` | `VARCHAR(150)` | `NOT NULL`, `UNIQUE` |
| `password` | `VARCHAR` | `NOT NULL`. Contraseña **cifrada** con BCrypt (`$2a$10$...`) |
| `activo` | `BOOLEAN` | `NOT NULL`, por defecto `true` |
| `fecha_registro` | `TIMESTAMP` | `NOT NULL`. La rellena la entidad con `@PrePersist` y no se puede modificar |

#### `roles`

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `BIGSERIAL` | Clave primaria |
| `nombre` | `VARCHAR(30)` | `NOT NULL`, `UNIQUE`: `ROLE_USER`, `ROLE_MONITOR`, `ROLE_ADMIN` |

#### `usuario_roles` — tabla intermedia N:M pura

| Columna | Tipo | Restricciones |
|---|---|---|
| `usuario_id` | `BIGINT` | FK → `usuarios`, `ON DELETE CASCADE` |
| `rol_id` | `BIGINT` | FK → `roles` |
| | | Clave primaria compuesta `(usuario_id, rol_id)` |

### Notas del diseño

- **Relación N:M con `@ManyToMany` y `@JoinTable`.** En Java, un `Usuario` tiene un `Set<Rol>`, y JPA se encarga de leer y escribir la tabla intermedia `usuario_roles`.
- **`Set` y no `List`:** un usuario no puede tener el mismo rol repetido.
- **Carga `EAGER` de los roles:** se necesitan siempre que se carga un usuario (para el login y para generar el token).
- **`ON DELETE CASCADE`:** si se borra un usuario, sus filas de `usuario_roles` se borran solas.
- **Sin `@Data` de Lombok en las entidades:** genera `equals`, `hashCode` y `toString` con todos los campos, y con relaciones puede provocar bucles infinitos.

---

## 5. Arquitectura por capas

```mermaid
flowchart LR
    C[Cliente] --> F[Cadena de filtros<br/>Spring Security]
    F --> CT[controller]
    CT --> S[service<br/>interfaz]
    S --> SI[service/impl]
    SI --> R[repository]
    R --> DB[(usuarios_db)]
    SI --> M[mapper]
    F -. 401 / 403 .-> E[exception<br/>ManejadorGlobalExcepciones]
    CT -. 400 / 404 / 409 .-> E
```

| Paquete | Responsabilidad |
|---|---|
| `controller` | Recibe las peticiones HTTP, valida los datos (`@Valid`) y devuelve la respuesta. `AuthController` (público) y `UsuarioController` (protegido) |
| `service` + `service/impl` | Las reglas de negocio. El controller depende de la **interfaz** |
| `repository` | Acceso a la base de datos con Spring Data JPA |
| `entity` | Entidades JPA: `Usuario` y `Rol` |
| `dto` | Datos que entran y salen de la API, como `record`. La contraseña nunca forma parte de una respuesta |
| `mapper` | Conversión de entidad a DTO. Las entidades nunca salen de la capa de servicio |
| `security` | Generación de tokens (`TokenService`), carga de usuarios para el login (`UsuarioDetallesService`) y gestión de los 401/403 de la cadena de filtros (`ManejadorErroresSeguridad`) |
| `config` | Reglas de seguridad (`SecurityConfig`), propiedades del JWT (`JwtPropiedades`) y documentación OpenAPI (`OpenApiConfig`) |
| `exception` | Excepciones de negocio y el manejador global de errores (`ManejadorGlobalExcepciones`) |

---

## 6. Seguridad y tokens JWT

### Funcionamiento

```mermaid
sequenceDiagram
    participant C as Cliente
    participant F as Filtros de seguridad
    participant A as AuthController
    participant U as UsuarioController
    C->>A: POST /api/auth/login (email + contraseña)
    A->>A: AuthenticationManager: busca el usuario y compara la contraseña con BCrypt
    A-->>C: 200 · token JWT firmado (válido 60 minutos)
    C->>F: GET /api/usuarios/me · Authorization: Bearer <token>
    F->>F: JwtDecoder: comprueba la firma y la caducidad, y lee los roles
    F->>U: Petición autenticada
    U-->>C: 200 · datos del usuario
```

- **Sin estado (*stateless*):** el servidor no guarda sesiones; cada petición se identifica solo por su token. Por eso **CSRF está desactivado** (es una protección para aplicaciones con cookies de sesión).
- **Firma HS256** con una clave simétrica (`JWT_SECRETO`, de al menos 32 bytes). La clave nunca se sube al repositorio: está en el fichero `.env` en desarrollo y en una variable de entorno en Docker o producción.
- **Caducidad:** 60 minutos (`seguridad.jwt.expiracion-minutos`).

### Contenido del token

| Claim | Ejemplo | Significado |
|---|---|---|
| `iss` | `"servicio-usuarios"` | Quién emitió el token |
| `sub` | `"ana@mail.com"` | De quién es (el email) |
| `usuarioId` | `1` | El id del usuario en `usuarios_db` |
| `roles` | `["ROLE_USER", "ROLE_ADMIN"]` | Sus roles (**solo** roles; ver nota) |
| `iat` | `1798030666` | Cuándo se emitió (segundos desde 1970) |
| `exp` | `1798034266` | Cuándo caduca |

> 🔍 **Solo roles en el claim `roles`:** Spring Security 7 añade a los usuarios autenticados autoridades de autenticación multifactor, como `FACTOR_PASSWORD`. Se detectó al inspeccionar el token con jwt.io, y `TokenService` las filtra para que el token contenga **únicamente** las autoridades que empiezan por `ROLE_`.

> ⚠️ El contenido de un JWT **se puede leer** (solo está codificado, no cifrado). La firma impide **modificarlo**, pero nunca se debe guardar información sensible dentro.

### Reglas de acceso (`SecurityConfig`)

Se comprueban **en orden** y se aplica la primera que encaja:

| Ruta | Acceso |
|---|---|
| `/error` | Público (para que los errores internos no se conviertan en 401) |
| `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**` | Público (documentación) |
| `POST /api/auth/registro`, `POST /api/auth/login` | Público |
| `GET /api/usuarios/me` | Cualquier usuario con token |
| `GET /api/usuarios/{id}` | Solo `ROLE_ADMIN` |
| Todo lo demás | Cualquier usuario con token |

---

## 7. API

Documentada con **Swagger UI** en `http://localhost:8081/swagger-ui.html`.

| Método | Endpoint | Acceso | Respuestas |
|---|---|---|---|
| `POST` | `/api/auth/registro` | 🌐 Público | `201` + cabecera `Location` · `400` · `409` |
| `POST` | `/api/auth/login` | 🌐 Público | `200` con el token · `400` · `401` · `403` (cuenta desactivada) |
| `GET` | `/api/usuarios/me` | 🔑 Con token | `200` · `401` · `404` (el usuario se borró después de hacer login) |
| `GET` | `/api/usuarios/{id}` | 🛠️ `ROLE_ADMIN` | `200` · `401` · `403` · `404` |

**Ejemplo de respuesta del login:**

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tipo": "Bearer",
  "expiraEnSegundos": 3600
}
```

---

## 8. Errores

Todos los errores siguen el formato **ProblemDetail** ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)) con `Content-Type: application/problem+json`, y se construyen en **un único sitio**: `ManejadorGlobalExcepciones`.

Los 401 y 403 de la **cadena de filtros** (que ocurren antes de llegar al controller) se reenvían a ese mismo manejador a través de `ManejadorErroresSeguridad`, para que **toda la API** responda con el mismo formato.

| Código | `title` | Cuándo |
|---|---|---|
| `400` | Datos no válidos | No se cumplen las validaciones. Incluye el campo `errores` con el detalle de cada campo |
| `400` | JSON mal formado | El cuerpo de la petición no es un JSON válido |
| `401` | Credenciales incorrectas | Email o contraseña incorrectos en el login |
| `401` | No autenticado | Falta el token, es falso o ha caducado. Incluye la cabecera `WWW-Authenticate: Bearer` |
| `403` | Cuenta desactivada | Login correcto, pero el usuario no está activo |
| `403` | Acceso denegado | Token válido, pero sin el rol necesario |
| `404` | Recurso no encontrado | El usuario buscado no existe |
| `409` | Email ya registrado | El email ya pertenece a otro usuario |

---

## 9. Tests

**25 tests** organizados por capas:

| Tipo | Clase | Tests | Herramientas |
|---|---|---|---|
| Unitario | `UsuarioServiceImplTest` | 7 | JUnit 5, Mockito, AssertJ |
| Capa web | `AuthControllerTest` | 6 | `@WebMvcTest`, MockMvc |
| Capa web + seguridad | `UsuarioControllerTest` | 5 | `@WebMvcTest`, Spring Security Test (`jwt()`) |
| Integración (datos) | `UsuarioRepositoryTest` | 6 | `@DataJpaTest`, Testcontainers |
| Integración (completa) | `ServicioUsuariosApplicationTests` | 1 | `@SpringBootTest`, Testcontainers |

Los tests de integración usan su propio perfil (`test`) y un **PostgreSQL 17 temporal** creado con Testcontainers, así que no dependen del fichero `.env` ni de la base de datos de desarrollo.

---

## 10. Relación con los otros microservicios

| Servicio | Relación |
|---|---|
| `api-gateway` (fase 3) | Validará el token en la entrada y enrutará las peticiones a este servicio |
| `servicio-reservas` (fase 2) | **No llama** a este servicio: valida el token con la misma clave y saca de él el `usuarioId` y los roles |
| Resto de servicios | Igual: confían en el token porque está firmado |

> 💡 Meter el `usuarioId` y los `roles` en el token evita que los demás servicios tengan que consultar la base de datos de usuarios en cada petición.

---

## 11. Mejoras previstas

| Mejora | Motivo |
|---|---|
| **Firma RSA** (clave privada para firmar, pública para validar) | Que los demás servicios puedan validar los tokens **sin conocer la clave** con la que se firman |
| **Endpoints de administración de roles** (asignar `ROLE_MONITOR` o `ROLE_ADMIN`) | Hoy se asignan directamente en la base de datos |
| **Usuario administrador inicial** en el entorno de desarrollo | Para no tener que crearlo a mano |
| **Cambio de contraseña** y **desactivación de cuentas** desde la API | Funcionalidades habituales de cualquier aplicación |
| **Login con Google** (OAuth2) | Previsto junto con el frontend en Angular |
| **Exportar la colección de Postman** a la carpeta `postman/` | Para que cualquiera pueda probar la API con un clic |
