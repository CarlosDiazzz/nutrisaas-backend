# Changelog — NutriSaaS Backend

Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/). Las versiones siguen las iteraciones (Sprint) del proyecto.

## [0.3.0] — 2026-10-19 · Sprint 3: aplicación móvil del paciente

### Agregado
- **HU-23 · Invitar a la app.** Módulo `invitaciones`: código de 8 caracteres (`SecureRandom`, alfabeto sin ambiguos) del que solo se guarda el SHA-256, vigencia de 7 días y una invitación pendiente por paciente. `GET/POST/DELETE /api/pacientes/{id}/invitacion`, `POST /api/auth/movil/activar` (límite de 10 fallos por IP cada 15 minutos con Resilience4j; 429) y restablecer acceso.
- **HU-24 · Autenticación y datos del paciente.** `POST /api/auth/movil/login`, `/refresh` y `/logout` (token de renovación en el cuerpo, 30 días); `pacienteId` en el JWT y `TenantContext.pacienteIdActual()`; `GET /api/paciente/yo` y `/inicio`. Seguridad por rol por URL: `/api/paciente/**` solo `PACIENTE`.
- **HU-25 · Plan en el móvil.** `GET /api/paciente/plan` con el plan vigente, el menú de los 7 días, energía por tiempo y avisos de alergias.
- **HU-26 y HU-27 · Progreso.** `PUT/DELETE /api/paciente/registros/{fecha}` (un registro por día; sin fechas futuras ni de más de 90 días) y `GET /api/paciente/progreso` y `GET /api/pacientes/{id}/progreso` con la serie combinada de consultas y registros (rangos 1 mes, 3 meses y todo).
- **HU-28 · Notificaciones push.** Módulo `notificaciones`: bandeja (`GET /api/paciente/notificaciones`, `PATCH …/{id}/leida`, `POST …/leer-todas`), dispositivos (`POST /api/paciente/dispositivos`, `DELETE …/{token}`), puerto `NotificadorPush` con `ExpoPushAdaptador` (lotes de hasta 100, 5 s, `DeviceNotRegistered` borra el dispositivo) y envío `AFTER_COMMIT` y `@Async`. Avisos de cita, de plan activado y recordatorio semanal de peso (lunes 9:00 en la zona del consultorio).
- Migraciones `V2_3` (disparador de aislamiento de `menu_alimentos`), `V3` (invitaciones, registros de progreso, dispositivos, notificaciones y suscripciones) y `V3_1` (tipo y referencia de las notificaciones).
- Plantilla de pull request.

### Cambiado
- La lógica de tokens de renovación se extrae a `SesionService` y `CredencialesService`, compartida entre web y móvil sin cambiar el comportamiento de la web.
- `Dockerfile` de varias etapas con caché de Maven (BuildKit) y `cache: maven` en el CI.
- `avisosSinLeer` del inicio cuenta la bandeja de notificaciones.

### Corregido
- Carrera en la tarea semanal de recordatorios: se vuelve a verificar con el paciente bloqueado (`FOR UPDATE SKIP LOCKED` no bastaba).
- El cliente HTTP de Expo usa HTTP/1.1 (la negociación HTTP/2 agotaba el tiempo con varios mensajes).

### Pruebas
- 541 pruebas con `./mvnw clean verify` (185 unitarias, 26 de controlador, 16 de repositorio, 314 de integración); cobertura 97.6 % de líneas y 86.6 % de ramas.
- Seguridad por rol comprobada en vivo: 11 rutas del paciente y 56 del personal, sin fallas.

### Pendiente
- La entrega del push en un teléfono real no se verificó (requiere Android con Firebase o una cuenta de Apple Developer).

## [0.2.0] — 2026-10-16 · Sprint 2: cálculos nutricionales y planes de alimentación

### Agregado
- **HU-14 · IMC.** `CalculadoraImc` y `ClasificacionImc` (OMS) en el módulo de dominio puro `calculos`; consultas lo reutiliza.
- **HU-15 · Gasto energético.** `FormulaGeb` con Harris-Benedict, Harris-Benedict revisada y Mifflin-St Jeor (patrón estrategia, abierto/cerrado); `CalculadoraEnergia` (GET = GEB × factor). `POST /api/calculos/requerimiento` (vista previa sin guardar).
- **HU-16 · Macronutrientes.** `DistribucionMacros` con las reglas duras de la base y avisos AMDR. Regla de JaCoCo: `calculos.dominio` ≥ 90 % de líneas y ramas.
- **HU-17 · Catálogo SMAE.** Migración `V2` (planes, distribución, menú, catálogo) y datos de desarrollo solo en `dev`/`test`; `/api/catalogo/*` con búsqueda por similitud (`pg_trgm`).
- **HU-18 · Distribución de equivalentes.** Planes de alimentación con estado calculado, requerimiento, cuadrícula de equivalentes con totales y adecuación (`CalculadoraDistribucion`) y activación con cierre del plan anterior en una transacción (`SELECT … FOR UPDATE`, reintento ante deadlock y `planes_un_vigente`).
- **HU-19 · Menú semanal.** `GET/PUT /api/planes/{id}/menu`, contadores usado/distribuido, porciones con fracciones legibles, avisos de alergias e intolerancias (`ReglasAlergenos`, diccionario `nutrisaas.alergenos`) y `POST /api/planes/{id}/copiar-dia`.
- **HU-20 · Plantillas.** Listado `GET /api/planes?tipo=`, `POST /api/planes/plantillas`, `POST /api/planes/{id}/duplicar`, `DELETE /api/planes/{id}` y `plantillaId` al crear un plan; `DuplicadorPlan` como única implementación de copia. Solo el autor edita o elimina una plantilla.
- **HU-21 · PDF.** `GET /api/planes/{id}/pdf` con Thymeleaf y OpenHTMLtoPDF (fuente Inter incrustada); `GeneradorPdfPlan` como puerto.
- **HU-22 · Importar alimentos.** Migración `V2_2`; adaptadores de USDA FoodData Central y Open Food Facts con límite de peticiones, cortacircuitos, tiempo máximo y caché de 24 h (503 si fallan); `CalculadoraPorcionEquivalente`; `POST/PUT/DELETE /api/catalogo/alimentos`.
- Bitácora: `IMPORTAR_ALIMENTO`, `CREAR_PLAN`, `EDITAR_PLAN`, `ACTIVAR_PLAN`, `ELIMINAR_PLAN` y `DESCARGAR_PLAN_PDF`.
- Pruebas de seguridad de todos los endpoints nuevos (401 sin sesión, solo nutriólogos, 404 entre consultorios).

### Cambiado
- `Imc` y `ClasificacionImc` pasan de `consulta.domain` a `calculos.dominio`.
- Los subgrupos del catálogo se ordenan por grupo y nombre.
- CORS expone `Content-Disposition` para que el navegador lea el nombre del PDF.

### Corregido
- Deadlock (SQLSTATE 40P01) en citas simultáneas: `ReintentoPorConflicto` repite la operación completa y responde 409 si se agota.

### Pruebas
- 418 pruebas (171 unitarias, 26 de controlador, 16 de repositorio, 205 de integración con Testcontainers); cobertura 97.5 % de líneas y 84.9 % de ramas; `calculos.dominio` 100 % y 97.7 %.

## [0.1.0] — 2026-10-11 · Sprint 1 (incluido en este primer lanzamiento a `main`)

### Agregado
- HU-05, HU-06 y HU-13: autenticación (JWT y cookie de renovación) y Mi consultorio.
- HU-07 a HU-10: pacientes, expediente, alergias y consultas con medición.
- HU-11 y HU-12: agenda, recordatorios por correo e inicio.
- HU-02: modelo de datos multi-consultorio (`V1`).
