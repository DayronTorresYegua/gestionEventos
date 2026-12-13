# Gestión de Eventos

**Gestiona eventos desde una API REST con cuentas y permisos por rol.**

Consulta y modifica eventos usando JWT. Flyway prepara el esquema de la base de datos al arrancar.

## Quickstart

Usa JDK 25 y ejecuta estos comandos desde el directorio que contiene `build.gradle`. El perfil `dev` usa H2 en memoria. La contraseña del ejemplo es ficticia y solo sirve para la demostración local.

```bash
export APP_AUTH_DEV_ORGANIZER_PASSWORD='DemoLocal-2027'
bash gradlew bootRun --args='--spring.profiles.active=dev --server.address=127.0.0.1'
```

Con la API en marcha, ejecuta la colección desde otra terminal. Usa Python 3.9 o posterior.

```bash
APP_AUTH_DEV_ORGANIZER_PASSWORD='DemoLocal-2027' python3 evidencias/verificar_seguridad.py
```

La colección comprueba registro, login, `/auth/me`, CRUD, `403` para un participante y `401` tras el logout. Ejecuta las pruebas de Java con `bash gradlew test`.

## Autenticación y permisos

| Ruta | Acceso | Respuesta correcta |
| --- | --- | --- |
| `POST /auth/register` | Público | `201` con `id`, `username` y `rol` `PARTICIPANTE` |
| `POST /auth/login` | Público | `200` con `token` y `tokenType` `Bearer` |
| `GET /auth/me` | Autenticado | `200` con `id`, `username` y `rol` |
| `POST /auth/logout` | Autenticado | `204` y revocación del JWT presentado |
| `GET /api/v1/**` | `PARTICIPANTE` u `ORGANIZADOR` | Consulta de los recursos disponibles |
| Escrituras en `/api/v1/**` | `ORGANIZADOR` | Creación, edición o borrado según la ruta |

Registro y login reciben un objeto JSON con `username` y `password`. Envía el JWT en `Authorization: Bearer <token>` al llamar a una ruta protegida. La clave estándar de desarrollo se genera al arrancar. La lista de tokens revocados vive en memoria hasta su caducidad y se pierde al reiniciar.

El siguiente ejemplo requiere `curl` y `jq`. Crea una cuenta ficticia con nombre único, obtiene su JWT, consulta sus datos y cierra su sesión.

```bash
base='http://127.0.0.1:8080'
credenciales=$(jq -nc --arg usuario "demo-$$-$RANDOM" '{username:$usuario,password:"DemoLocal-2027"}')
curl -fsS -H 'Content-Type: application/json' --data "$credenciales" "$base/auth/register" | jq .
token=$(curl -fsS -H 'Content-Type: application/json' --data "$credenciales" "$base/auth/login" | jq -er .token)
curl -fsS -H "Authorization: Bearer $token" "$base/auth/me" | jq .
curl -fsS -o /dev/null -w 'Logout: %{http_code}\n' -X POST -H "Authorization: Bearer $token" "$base/auth/logout"
```

## Configuración

| Variable | Uso |
| --- | --- |
| `APP_CORS_ALLOWED_ORIGINS` | Orígenes exactos separados por comas. Por defecto, `http://localhost:4200`. CORS se aplica a `/auth/**` y `/api/**` y admite `Authorization` y `Content-Type`. |
| `APP_JWT_SECRET` | Clave de al menos 32 bytes codificada en Base64, obligatoria en `prod`. Puedes generarla con `openssl rand -base64 32`. |
| `APP_JWT_TTL` | Duración de cada token en ISO 8601. Por defecto, `PT15M`. |
| `APP_AUTH_DEV_ORGANIZER_PASSWORD` | Crea una cuenta `ORGANIZADOR` al arrancar con `dev` si se define. |
| `APP_AUTH_DEV_ORGANIZER_USERNAME` | Nombre de esa cuenta. Por defecto, `organizador-demo`. |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Conexión a PostgreSQL para `prod`, que se activa con `SPRING_PROFILES_ACTIVE=prod`. |

## Contrato y migraciones

El [contrato OpenAPI v1](src/main/resources/static/api-docs/gestioneventos-v1.yaml) cubre los cuatro endpoints de autenticación y el CRUD de eventos. Las pruebas MockMvc comparan códigos, cabeceras y campos obligatorios de las respuestas con el YAML.

Flyway aplica `V1` para eventos, organizadores y participantes, y `V2` para usuarios y roles. Hibernate valida el esquema en `dev`, `test` y `prod`. La [guía de Flyway](MIGRACIONES-FLYWAY.md) incluye el laboratorio de actualización con datos existentes.
