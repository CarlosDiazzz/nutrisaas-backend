# NutriSaaS — Backend

API REST (Spring Boot 3, Java 17) de NutriSaaS, plataforma SaaS de gestión nutricional (proyecto escolar ITO, Scrum).

Reglas de código: [CONVENCIONES.md](CONVENCIONES.md).

## Requisitos

- Java 17 (el proyecto compila con 17 o superior)
- Docker (las pruebas de integración usan Testcontainers)
- PostgreSQL 16 para correr la API (ver `nutrisaas-infra`)

## Cómo correrlo

```bash
cp .env.example .env            # y completa los valores
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

Con el perfil `dev` hay valores por defecto para Postgres en `localhost:5432`. Sin perfil, todas las variables de `.env.example` son obligatorias.

- Salud: <http://localhost:8080/actuator/health>
- Swagger UI: <http://localhost:8080/swagger-ui.html>

## Pruebas

```bash
./mvnw verify
```

## Variables de entorno

`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ORIGINS`.

## Ramas

`main` (producción) · `develop` (integración) · `feature/HU-xx-descripcion-corta` · `fix/HU-xx-descripcion`.
Un pull request por historia de usuario hacia `develop`.

## Base de datos

Aún no hay entidades ni migraciones: el modelo se está normalizando. Los cambios de esquema serán solo con migraciones Flyway en `src/main/resources/db/migration/`.
