-- =====================================================================
-- NutriSaaS · V4_1 — Detalle de la bitácora de administración (Sprint 4, HU-29)
-- ---------------------------------------------------------------------
-- La bitácora de administración debe decir QUÉ se hizo, no solo sobre qué recurso: el motivo de una suspensión
-- («Falta de pago»), el plan de un cambio («Profesional → Clínica»), el cobro registrado («$499.00 · TRANSFERENCIA»).
-- `recurso` (40 caracteres) y `recurso_id` no alcanzan para eso.
--
-- Aditiva: una columna opcional. Nunca guarda datos personales ni clínicos de pacientes, solo identificadores y
-- descripciones de la operación de la plataforma. No cambia V3 ni V4.
-- =====================================================================
ALTER TABLE bitacora_accesos ADD COLUMN detalle VARCHAR(255);

COMMENT ON COLUMN bitacora_accesos.detalle IS
  'Descripción corta de la operación (motivo de una suspensión, plan del cambio, monto del pago). Sin datos de pacientes.';
