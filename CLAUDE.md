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
- Crear una tabla de un consultorio sin `consultorio_id NOT NULL` ni llaves foráneas compuestas `(consultorio_id, …)`
- Borrar físicamente datos clínicos (usa baja lógica)
- Guardar datos derivados (edad, IMC, % de hidratos, vigencia): se calculan
- Proteger una regla de concurrencia solo con validación del servicio: también va una restricción en la base de datos
- Editar una migración ya aplicada (todo cambio de esquema es una migración nueva)
- Mapear columnas generadas (`rol`, `usuario_rol`) como insertables, o usar `Date`/`Timestamp` en lugar de `Instant`/`LocalDate`
- Exponer al cliente el nombre de una restricción o el SQL de un error de base de datos
- Fusionar un PR con el CI en rojo (si falla, se arregla en la misma rama)
