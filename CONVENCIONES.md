# Convenciones de código — NutriSaaS

Reglas que seguimos las tres personas del equipo y Claude Code. Si una regla estorba, se discute en el equipo y se cambia aquí; no se ignora en silencio.

## 1. Reglas generales (los 4 repositorios)

### 1.1 Principios

- **SOLID** como guía de diseño (hay ejemplos por repositorio).
- **KISS:** la solución más simple que cumpla la historia de usuario.
- **YAGNI:** no programar funciones "por si acaso" que no estén en una historia.
- **DRY con criterio:** extraer el código repetido a la **tercera** repetición, no antes. Una abstracción equivocada cuesta más que un poco de duplicación.
- **Separación de responsabilidades:** cada archivo, clase o función tiene una sola razón para cambiar.

### 1.2 Idioma y nombres

- El dominio se nombra en español y coincide con el modelo de datos: `Paciente`, `Cita`, `Consultorio`, `PlanAlimentacion`.
- Los sufijos técnicos van en inglés por convención del framework: `PacienteController`, `PacienteService`, `usePacientes`, `pacientesService`.
- Nombres que expliquen la intención. Booleanos con `es`/`tiene`/`puede`.
- Nada de números mágicos: constantes con nombre.

```java
// Correcto
private static final int DIAS_MAXIMOS_PARA_CANCELAR = 2;
boolean esActivo = paciente.esActivo();
double gasto = calcularGastoEnergeticoTotal(paciente);

// Incorrecto
if (dias > 2) { ... }
boolean activo = p.act;
double r = calc(p);
```

### 1.3 Funciones y archivos

- Funciones cortas (guía: ≤ 30 líneas) y con ≤ 3 parámetros; si se necesitan más, usar un objeto/record.
- Un archivo = una responsabilidad principal (un componente, un servicio, un controlador).
- Retornos tempranos en lugar de `if` anidados.
- Sin código comentado ni `console.log` / `System.out.println` en commits. Los comentarios explican el **por qué**, no el qué.

```js
// Correcto
function puedeCancelar(cita) {
  if (!cita) return false;
  if (cita.estaCancelada) return false;
  return cita.diasRestantes >= DIAS_MINIMOS_PARA_CANCELAR;
}

// Incorrecto
function puedeCancelar(cita) {
  if (cita) {
    if (!cita.estaCancelada) {
      if (cita.diasRestantes >= 2) { return true; }
    }
  }
  return false;
}
```

### 1.4 Errores

- Nunca tragar excepciones (`catch` vacío). Manejar, transformar o propagar.
- Mensajes de error al usuario en español y sin detalles técnicos.

```java
// Incorrecto
try { enviarCorreo(); } catch (Exception e) { }

// Correcto
try {
    enviarCorreo();
} catch (MailException e) {
    log.warn("No se pudo enviar el recordatorio de la cita {}", citaId, e);
    throw new ReglaDeNegocioException("No pudimos enviar el recordatorio. Intenta de nuevo.");
}
```

### 1.5 Seguridad (datos de salud = datos sensibles)

- Ningún secreto, contraseña o clave en el código; todo por variables de entorno. `.env` nunca se sube.
- No registrar en logs datos personales ni clínicos de pacientes (nombre, peso, diagnóstico, correo). Registrar IDs.
- Validar toda entrada en el backend aunque el frontend ya valide.
- El aislamiento por consultorio (multi-tenant) se garantiza en el backend; nunca se confía en el cliente.

```java
// Incorrecto
log.info("Paciente {} con diagnóstico {} registrado", paciente.getNombre(), paciente.getDiagnostico());

// Correcto
log.info("Paciente {} registrado", paciente.getId());
```

### 1.6 Git y flujo Scrum

- Ramas: `main` (producción), `develop` (integración), `feature/HU-xx-descripcion-corta`, `fix/HU-xx-descripcion`.
- Commits con **Conventional Commits en español**: `feat(pacientes): registrar paciente (HU-07)`, `fix(agenda): validar empalme de citas`, `chore`, `docs`, `test`, `refactor`.
- Un pull request por historia de usuario y por repositorio, hacia `develop`, con al menos una revisión aprobada.
- **Definición de Terminado:** compila, pasa lint y pruebas, respeta estas convenciones, cumple el criterio de validación de la historia y se revisó en PR.

## 2. Reglas del backend (nutrisaas-backend)

### 2.1 Arquitectura por capas dentro de cada módulo

| Capa | Responsabilidad | Puede depender de | NO puede |
| --- | --- | --- | --- |
| `controller` | Recibir HTTP, validar formato (`@Valid`), llamar al servicio, devolver `ResponseEntity` con el código correcto | `service`, `dto` | Contener reglas de negocio, usar repositorios, devolver entidades |
| `service` | Reglas de negocio, transacciones, orquestación | `repository`, `domain`, `mapper`, interfaces de otros servicios | Conocer HTTP (`HttpServletRequest`, `ResponseEntity`) |
| `repository` | Acceso a datos con Spring Data JPA | `domain` | Tener lógica de negocio |
| `domain` | Entidades y reglas propias del objeto (p. ej. `cita.cancelar()`) | Nada de capas superiores | Depender de controladores o DTOs |
| `dto` | Records inmutables de entrada (`...Request`) y salida (`...Response`) con Bean Validation | — | Tener lógica |
| `mapper` | Convertir entidad ↔ DTO | `domain`, `dto` | Acceder a la base de datos |

- Un módulo no usa el repositorio de otro módulo; si `agenda` necesita datos de `paciente`, llama a `PacienteService`.
- **Nunca** exponer entidades JPA en la API; siempre DTOs.

### 2.2 SOLID aplicado

- **S:** `PacienteController` solo maneja HTTP; `PacienteServiceImpl` solo reglas de pacientes; los cálculos nutricionales van en su propia clase, no dentro del servicio de pacientes.
- **O:** lo que varía se modela con interfaces y estrategias. Ejemplo (Sprint 2): `FormulaGastoEnergetico` con `HarrisBenedict` y `MifflinStJeor`; agregar una fórmula nueva no modifica las existentes.
- **L:** cualquier implementación de una interfaz debe poder sustituir a otra sin romper a quien la usa (p. ej. un `EnviadorNotificacion` de correo o de push).
- **I:** interfaces pequeñas y específicas (`EnviadorCorreo`, `EnviadorPush`), no una interfaz gigante.
- **D:** los servicios dependen de interfaces (repositorios, enviadores) inyectadas por constructor. Los servicios se exponen como interfaz `PacienteService` + implementación `PacienteServiceImpl`.

### 2.3 Reglas concretas

- Inyección **solo por constructor** con campos `final`. Prohibido `@Autowired` en campos.

```java
// Incorrecto
@Autowired private PacienteRepository repositorio;

// Correcto
private final PacienteRepository repositorio;
public PacienteServiceImpl(PacienteRepository repositorio) { this.repositorio = repositorio; }
```

- `@Transactional` en la capa de servicio; `@Transactional(readOnly = true)` en consultas.
- El `consultorioId` se obtiene **siempre** de `TenantContext` (del JWT). Nunca de un `@PathVariable`, `@RequestParam` ni del body. Toda consulta de datos de un consultorio filtra por él.

```java
// Incorrecto: el cliente decide de qué consultorio quiere los datos
@GetMapping("/api/pacientes")
Page<PacienteResponse> listar(@RequestParam UUID consultorioId, Pageable p) { ... }

// Correcto: el servicio lee el consultorio del JWT
UUID consultorioId = TenantContext.consultorioIdActual();
return repositorio.findByConsultorioId(consultorioId, pageable).map(mapper::aResponse);
```

- Autorización por rol con `@PreAuthorize` en el controlador.
- Errores con las excepciones de `shared/exception`; el `GlobalExceptionHandler` las convierte en `ProblemDetail`. Los controladores no hacen `try/catch` para armar respuestas de error.
- REST: rutas en plural y en español (`/api/pacientes`, `/api/citas/{id}`), verbos HTTP correctos, `201 Created` con `Location` al crear, `204 No Content` al eliminar, listados paginados con `Pageable`.
- Logs con SLF4J (`private static final Logger log`), niveles adecuados, sin datos personales.
- Cambios de base de datos **solo** con migraciones Flyway versionadas; nunca `ddl-auto=update`.
- Pruebas: servicios con JUnit 5 + Mockito; controladores con `@WebMvcTest`; integración con Testcontainers. Nombres descriptivos: `deberiaRechazarCitaCuandoSeEmpalma()`. Toda regla de negocio y todo filtro por consultorio tiene prueba.

