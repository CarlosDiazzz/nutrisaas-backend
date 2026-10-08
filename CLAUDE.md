# NutriSaaS Backend

API REST Spring Boot 3 / Java 17 de NutriSaaS (SaaS de gestión nutricional multi-consultorio).

@CONVENCIONES.md

## Comandos

- Pruebas + build: `./mvnw verify` (requiere Docker para Testcontainers)
- Solo pruebas: `./mvnw test`
- Correr local: `SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run`
- No hay linter configurado todavía.

## NUNCA hagas

- Exponer entidades en la API (usa DTOs)
- Inyección por campo (`@Autowired` en atributos)
- Lógica de negocio en controladores
- Leer `consultorioId` de la petición (siempre de `TenantContext`)
- `ddl-auto=update`
- Secretos en `application.yml`
- Registrar datos de pacientes en logs
- Crear entidades o migraciones sin que la historia lo pida
