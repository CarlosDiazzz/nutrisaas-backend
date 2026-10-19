-- =====================================================================
-- NutriSaaS · V3_1 · Tipo y referencia de las notificaciones (HU-28)
--
-- La bandeja de la app necesita saber de qué es cada aviso para abrir la pantalla correcta al tocarlo
-- (cita → Inicio, plan → Mi plan, progreso → hoja de registrar el peso). V3 no lo guardaba; las filas
-- existentes (ninguna: la tabla no se usaba) quedarían como CITA. No se edita V3.
-- =====================================================================

ALTER TABLE notificaciones
  ADD COLUMN tipo          VARCHAR(10) NOT NULL DEFAULT 'CITA'
             CHECK (tipo IN ('CITA', 'PLAN', 'PROGRESO')),
  ADD COLUMN referencia_id BIGINT;      -- id de la cita o del plan; nulo en PROGRESO

ALTER TABLE notificaciones ALTER COLUMN tipo DROP DEFAULT;

COMMENT ON COLUMN notificaciones.referencia_id IS 'Id de la cita (CITA) o del plan (PLAN) a los que se refiere el aviso.';
