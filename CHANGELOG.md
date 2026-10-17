# Changelog — NutriSaaS Backend

Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/). Las versiones siguen las iteraciones (Sprint) del proyecto.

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
