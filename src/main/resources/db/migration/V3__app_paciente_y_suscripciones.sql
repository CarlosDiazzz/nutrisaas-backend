-- =====================================================================
-- NutriSaaS · V3 · Aplicación móvil del paciente y suscripciones
-- (Sprints 3 y 4: HU-23 a HU-30)
-- =====================================================================

-- Invitación para que el paciente active su cuenta en la app (HU-23)
CREATE TABLE invitaciones (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id  BIGINT       NOT NULL,
  paciente_id     BIGINT       NOT NULL,
  email           VARCHAR(150) NOT NULL CHECK (email = lower(email)),
  token_hash      CHAR(64)     NOT NULL UNIQUE,
  expira_en       TIMESTAMPTZ  NOT NULL,
  aceptada_en     TIMESTAMPTZ,
  revocada_en     TIMESTAMPTZ,
  created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
  FOREIGN KEY (consultorio_id, paciente_id) REFERENCES pacientes (consultorio_id, id),
  CHECK (aceptada_en IS NULL OR revocada_en IS NULL)
);
-- A lo más una invitación pendiente por paciente: al reenviar, la anterior se revoca
-- en la misma transacción.
CREATE INDEX ix_invitaciones_paciente ON invitaciones (paciente_id);
CREATE UNIQUE INDEX ux_invitaciones_pendiente ON invitaciones (paciente_id)
  WHERE aceptada_en IS NULL AND revocada_en IS NULL;

-- Peso y medidas capturados por el paciente (HU-26 y HU-27)
CREATE TABLE registros_progreso (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id  BIGINT       NOT NULL,
  paciente_id     BIGINT       NOT NULL,
  fecha           DATE         NOT NULL,
  peso_kg         NUMERIC(5,2) NOT NULL CHECK (peso_kg > 0 AND peso_kg < 500),
  cintura_cm      NUMERIC(4,1) CHECK (cintura_cm > 0),
  notas           VARCHAR(255),
  created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
  FOREIGN KEY (consultorio_id, paciente_id) REFERENCES pacientes (consultorio_id, id),
  UNIQUE (paciente_id, fecha)    -- un registro por día; también sirve como índice para las gráficas
);

-- Dispositivos para notificaciones push (HU-28). Pertenecen a la cuenta, no al consultorio.
CREATE TABLE dispositivos_push (
  id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  usuario_id       BIGINT       NOT NULL REFERENCES usuarios (id),
  expo_push_token  VARCHAR(255) NOT NULL UNIQUE,
  plataforma       VARCHAR(10)  NOT NULL CHECK (plataforma IN ('ANDROID', 'IOS')),
  created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
  ultimo_uso_en    TIMESTAMPTZ
);
CREATE INDEX ix_dispositivos_usuario ON dispositivos_push (usuario_id);

CREATE TABLE notificaciones (
  id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  usuario_id  BIGINT       NOT NULL REFERENCES usuarios (id),
  titulo      VARCHAR(120) NOT NULL,
  mensaje     VARCHAR(500) NOT NULL,
  leida_en    TIMESTAMPTZ,
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_notificaciones_bandeja ON notificaciones (usuario_id, created_at DESC);

-- ---------------------------------------------------------------------
-- Suscripciones (HU-30)
-- precio_mensual en suscripciones NO depende de plan_id: es el precio pactado
-- en ese periodo y se conserva aunque el plan cambie de precio después.
-- El estado "vigente/vencida" no se guarda: se deriva de las fechas.
-- ---------------------------------------------------------------------
CREATE TABLE planes_suscripcion (
  id              SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  nombre          VARCHAR(60)   NOT NULL UNIQUE,
  precio_mensual  NUMERIC(10,2) NOT NULL CHECK (precio_mensual >= 0),
  max_pacientes   INTEGER       CHECK (max_pacientes > 0),   -- NULL = ilimitado
  activo          BOOLEAN       NOT NULL DEFAULT true
);

CREATE TABLE suscripciones (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id  BIGINT        NOT NULL REFERENCES consultorios (id),
  plan_id         SMALLINT      NOT NULL REFERENCES planes_suscripcion (id),
  es_prueba       BOOLEAN       NOT NULL DEFAULT false,
  precio_mensual  NUMERIC(10,2) NOT NULL CHECK (precio_mensual >= 0),
  fecha_inicio    DATE          NOT NULL,
  fecha_fin       DATE          NOT NULL,
  cancelada_en    TIMESTAMPTZ,
  created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
  CHECK (fecha_fin > fecha_inicio),
  -- Un consultorio no puede tener dos periodos de suscripción traslapados
  CONSTRAINT suscripciones_sin_traslape EXCLUDE USING gist (
    consultorio_id WITH =,
    daterange(fecha_inicio, fecha_fin) WITH &&
  ) WHERE (cancelada_en IS NULL)
);

-- Una consulta muy frecuente: "¿el consultorio tiene una suscripción vigente hoy?"
CREATE VIEW v_suscripcion_vigente AS
SELECT s.*
FROM suscripciones s
WHERE s.cancelada_en IS NULL
  AND current_date >= s.fecha_inicio
  AND current_date <  s.fecha_fin;
