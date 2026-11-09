-- =====================================================================
-- NutriSaaS · V4 — Operación de suscripciones (Sprint 4: HU-29 y HU-30)
-- ---------------------------------------------------------------------
-- Las tablas planes_suscripcion y suscripciones llegaron con V3, pero
-- nadie las usaba. Esta migración:
--   1. agrega max_nutriologos al catálogo de planes y lo siembra
--      (Básico, Profesional y Clínica);
--   2. crea pagos_suscripcion: cada pago registrado por el administrador
--      da origen a un periodo de suscripción (1 pago = 1 periodo);
--   3. da 30 días de prueba del plan Profesional a los consultorios que
--      ya existen y no tienen ningún periodo.
--
-- Convención de fechas (la misma del EXCLUDE de V3):
--   daterange(fecha_inicio, fecha_fin) es [inicio, fin): fecha_fin es el
--   PRIMER DÍA SIN servicio. Un periodo del 01/11 al 30/11 se guarda como
--   fecha_inicio = 2026-11-01, fecha_fin = 2026-12-01. La interfaz muestra
--   fecha_fin − 1 día.
--
-- El estado de la suscripción (prueba, al corriente, por vencer, vencida,
-- suspendido) NO se guarda: se calcula con la fecha de hoy en la zona
-- horaria del consultorio (ver CONTEXTO_SPRINT4.md).
-- =====================================================================

-- 1. Catálogo de planes ------------------------------------------------
ALTER TABLE planes_suscripcion
  ADD COLUMN max_nutriologos INTEGER CHECK (max_nutriologos > 0);   -- NULL = ilimitado

COMMENT ON COLUMN planes_suscripcion.max_pacientes   IS 'Pacientes activos (fecha_baja IS NULL) permitidos. NULL = ilimitado.';
COMMENT ON COLUMN planes_suscripcion.max_nutriologos IS 'Nutriólogos permitidos en el consultorio. NULL = ilimitado.';

INSERT INTO planes_suscripcion (nombre, precio_mensual, max_pacientes, max_nutriologos) VALUES
  ('Básico',      299.00,   30,    1),
  ('Profesional', 499.00,  150,    3),
  ('Clínica',     899.00, NULL, NULL);

-- Destino de la llave foránea compuesta de pagos_suscripcion: garantiza
-- que el pago y el periodo pertenezcan al mismo consultorio.
ALTER TABLE suscripciones
  ADD CONSTRAINT ux_suscripciones_consultorio_id UNIQUE (consultorio_id, id);

CREATE INDEX ix_suscripciones_consultorio_fin
  ON suscripciones (consultorio_id, fecha_fin DESC)
  WHERE cancelada_en IS NULL;

-- 2. Pagos ----------------------------------------------------------------
CREATE TABLE pagos_suscripcion (
  id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id   BIGINT        NOT NULL,
  suscripcion_id   BIGINT        NOT NULL,
  monto            NUMERIC(10,2) NOT NULL CHECK (monto > 0),
  metodo           VARCHAR(20)   NOT NULL
                   CHECK (metodo IN ('TRANSFERENCIA', 'DEPOSITO', 'EFECTIVO', 'OTRO')),
  referencia       VARCHAR(80),
  pagado_el        DATE          NOT NULL,
  registrado_por   BIGINT        NOT NULL REFERENCES administradores (usuario_id),
  notas            VARCHAR(255),
  created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
  FOREIGN KEY (consultorio_id, suscripcion_id) REFERENCES suscripciones (consultorio_id, id),
  CONSTRAINT ux_pagos_un_pago_por_periodo UNIQUE (suscripcion_id)
);
COMMENT ON TABLE pagos_suscripcion IS
  'Pago manual (transferencia, depósito...) que el administrador registra. Cada pago origina exactamente un periodo de suscripción. El pago en línea queda fuera del alcance.';

CREATE INDEX ix_pagos_consultorio ON pagos_suscripcion (consultorio_id, pagado_el DESC);

-- 3. Prueba de 30 días para los consultorios existentes -----------------
-- Solo para los que no tienen ningún periodo. Los consultorios nuevos
-- reciben su prueba desde el código de registro (HU-30), no desde aquí.
INSERT INTO suscripciones (consultorio_id, plan_id, es_prueba, precio_mensual, fecha_inicio, fecha_fin)
SELECT c.id,
       p.id,
       true,
       0,
       (now() AT TIME ZONE c.zona_horaria)::date,
       (now() AT TIME ZONE c.zona_horaria)::date + 30
FROM consultorios c
CROSS JOIN planes_suscripcion p
WHERE p.nombre = 'Profesional'
  AND NOT EXISTS (SELECT 1 FROM suscripciones s WHERE s.consultorio_id = c.id);
