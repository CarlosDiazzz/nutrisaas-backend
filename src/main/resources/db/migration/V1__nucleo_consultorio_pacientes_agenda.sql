-- =====================================================================
-- NutriSaaS · V1 · Núcleo: consultorios, cuentas, pacientes, expediente
-- y agenda (Sprint 1: HU-05 a HU-13)
-- PostgreSQL 16+ · Esquema normalizado a 3FN (ver ANALISIS_NORMALIZACION.md)
--
-- Convenciones
--   * Llaves primarias: BIGINT GENERATED ALWAYS AS IDENTITY.
--   * Toda tabla que pertenece a un consultorio (tenant) lleva consultorio_id
--     y se relaciona con llaves foráneas COMPUESTAS (consultorio_id, x_id):
--     la base de datos impide relacionar filas de consultorios distintos.
--   * Fechas con hora: TIMESTAMPTZ (UTC). Fechas sin hora: DATE.
--   * Nada se borra físicamente si es dato clínico (NOM-004): ON DELETE RESTRICT
--     y baja lógica.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS btree_gist;   -- restricciones EXCLUDE con columnas escalares
CREATE EXTENSION IF NOT EXISTS pg_trgm;      -- búsqueda de pacientes por nombre

-- ---------------------------------------------------------------------
-- Función común: mantiene updated_at aunque el cambio no venga de la API
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_actualizar_updated_at() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END;
$$;

-- =====================================================================
-- 1. CONSULTORIOS (tenant)
-- =====================================================================
CREATE TABLE consultorios (
  id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  nombre        VARCHAR(150) NOT NULL CHECK (btrim(nombre) <> ''),
  telefono      VARCHAR(10)  CHECK (telefono ~ '^[0-9]{10}$'),
  direccion     VARCHAR(255),
  zona_horaria  VARCHAR(40)  NOT NULL DEFAULT 'America/Mexico_City',
  estado        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVO'
                CHECK (estado IN ('ACTIVO', 'SUSPENDIDO')),
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
COMMENT ON TABLE consultorios IS 'Inquilino (tenant) del SaaS. Toda la información clínica pertenece a un consultorio.';

CREATE TABLE horarios_atencion (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id  BIGINT   NOT NULL REFERENCES consultorios (id),
  dia_semana      SMALLINT NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),  -- 1 = lunes (ISO 8601)
  hora_inicio     TIME     NOT NULL,
  hora_fin        TIME     NOT NULL,
  CHECK (hora_fin > hora_inicio),
  -- Dos bloques del mismo día no pueden traslaparse
  CONSTRAINT horarios_sin_traslape EXCLUDE USING gist (
    consultorio_id WITH =,
    dia_semana     WITH =,
    tsrange(DATE '2000-01-01' + hora_inicio, DATE '2000-01-01' + hora_fin) WITH &&
  )
);
COMMENT ON TABLE horarios_atencion IS 'Un renglón por bloque de atención (1FN: el horario no se guarda como texto libre).';

-- =====================================================================
-- 2. CUENTAS Y PERFILES (generalización / especialización)
--    usuarios guarda SOLO credenciales y estado de la cuenta;
--    los datos de la persona viven en su perfil (administradores,
--    nutriologos o pacientes), para no repetirlos.
-- =====================================================================
CREATE TABLE usuarios (
  id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  email              VARCHAR(150) NOT NULL UNIQUE CHECK (email = lower(email) AND email LIKE '%_@_%'),
  password_hash      VARCHAR(255) NOT NULL,                 -- {argon2}... (DelegatingPasswordEncoder)
  rol                VARCHAR(20)  NOT NULL CHECK (rol IN ('ADMIN', 'NUTRIOLOGO', 'PACIENTE')),
  activo             BOOLEAN      NOT NULL DEFAULT true,
  intentos_fallidos  SMALLINT     NOT NULL DEFAULT 0 CHECK (intentos_fallidos >= 0),
  bloqueado_hasta    TIMESTAMPTZ,
  ultimo_acceso_en   TIMESTAMPTZ,
  created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
  UNIQUE (id, rol)   -- permite que cada perfil verifique el rol de la cuenta
);
COMMENT ON TABLE usuarios IS 'Cuenta de acceso. No contiene datos personales: solo credenciales y estado.';

CREATE TABLE administradores (
  usuario_id        BIGINT PRIMARY KEY,
  rol               VARCHAR(20) GENERATED ALWAYS AS ('ADMIN') STORED,
  nombre            VARCHAR(100) NOT NULL,
  primer_apellido   VARCHAR(100) NOT NULL,
  segundo_apellido  VARCHAR(100),
  FOREIGN KEY (usuario_id, rol) REFERENCES usuarios (id, rol)
);

CREATE TABLE nutriologos (
  usuario_id          BIGINT PRIMARY KEY,
  rol                 VARCHAR(20) GENERATED ALWAYS AS ('NUTRIOLOGO') STORED,
  consultorio_id      BIGINT       NOT NULL REFERENCES consultorios (id),
  nombre              VARCHAR(100) NOT NULL,
  primer_apellido     VARCHAR(100) NOT NULL,
  segundo_apellido    VARCHAR(100),
  cedula_profesional  VARCHAR(20)  UNIQUE CHECK (cedula_profesional ~ '^[0-9]{7,8}$'),
  especialidad        VARCHAR(100),
  es_responsable      BOOLEAN      NOT NULL DEFAULT false,
  created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
  FOREIGN KEY (usuario_id, rol) REFERENCES usuarios (id, rol),
  UNIQUE (consultorio_id, usuario_id)         -- destino de llaves foráneas compuestas
);
-- Un solo nutriólogo responsable por consultorio
CREATE UNIQUE INDEX ux_nutriologos_responsable ON nutriologos (consultorio_id) WHERE es_responsable;

CREATE TABLE refresh_tokens (
  id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  usuario_id   BIGINT      NOT NULL REFERENCES usuarios (id),
  familia      UUID        NOT NULL,          -- todos los tokens rotados de una misma sesión
  token_hash   CHAR(64)    NOT NULL UNIQUE,   -- SHA-256 en hexadecimal; el token nunca se guarda
  expira_en    TIMESTAMPTZ NOT NULL,
  usado_en     TIMESTAMPTZ,                   -- se llena al rotarlo; reutilizarlo revoca la familia
  revocado_en  TIMESTAMPTZ,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK (expira_en > created_at)
);
CREATE INDEX ix_refresh_tokens_familia ON refresh_tokens (familia);
CREATE INDEX ix_refresh_tokens_usuario ON refresh_tokens (usuario_id);

-- =====================================================================
-- 3. PACIENTES Y EXPEDIENTE CLÍNICO
-- =====================================================================
CREATE TABLE pacientes (
  id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id    BIGINT       NOT NULL REFERENCES consultorios (id),
  usuario_id        BIGINT,                         -- cuenta de la app; nula hasta aceptar la invitación
  usuario_rol       VARCHAR(20)  GENERATED ALWAYS AS ('PACIENTE') STORED,
  nombre            VARCHAR(100) NOT NULL CHECK (btrim(nombre) <> ''),
  primer_apellido   VARCHAR(100) NOT NULL CHECK (btrim(primer_apellido) <> ''),
  segundo_apellido  VARCHAR(100),
  fecha_nacimiento  DATE         NOT NULL CHECK (fecha_nacimiento > DATE '1900-01-01'),
  sexo              CHAR(1)      NOT NULL CHECK (sexo IN ('F', 'M')),   -- sexo biológico (ecuaciones de GEB)
  telefono          VARCHAR(10)  CHECK (telefono ~ '^[0-9]{10}$'),
  email_contacto    VARCHAR(150) CHECK (email_contacto = lower(email_contacto)),
  fecha_baja        TIMESTAMPTZ,                    -- baja lógica (NOM-004: el historial se conserva)
  created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
  FOREIGN KEY (usuario_id, usuario_rol) REFERENCES usuarios (id, rol),
  UNIQUE (consultorio_id, id),                      -- destino de llaves foráneas compuestas
  UNIQUE (consultorio_id, usuario_id)               -- una cuenta puede ser paciente en varios consultorios, una vez en cada uno
);
COMMENT ON COLUMN pacientes.email_contacto IS 'Correo para recordatorios; puede diferir del correo de acceso (usuarios.email).';
-- Búsqueda por nombre dentro del consultorio (HU-08)
CREATE INDEX ix_pacientes_nombre_trgm ON pacientes USING gin (
  lower(nombre || ' ' || primer_apellido || ' ' || coalesce(segundo_apellido, '')) gin_trgm_ops
);
CREATE INDEX ix_pacientes_activos ON pacientes (consultorio_id, primer_apellido) WHERE fecha_baja IS NULL;
-- La app del paciente busca sus registros por cuenta
CREATE INDEX ix_pacientes_usuario ON pacientes (usuario_id) WHERE usuario_id IS NOT NULL;

-- Consentimiento expreso para datos sensibles de salud (LFPDPPP 2025)
CREATE TABLE consentimientos_privacidad (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id  BIGINT      NOT NULL,
  paciente_id     BIGINT      NOT NULL,
  version_aviso   VARCHAR(20) NOT NULL,
  medio           VARCHAR(10) NOT NULL CHECK (medio IN ('DIGITAL', 'PAPEL')),
  otorgado_en     TIMESTAMPTZ NOT NULL DEFAULT now(),
  revocado_en     TIMESTAMPTZ,
  FOREIGN KEY (consultorio_id, paciente_id) REFERENCES pacientes (consultorio_id, id),
  CHECK (revocado_en IS NULL OR revocado_en >= otorgado_en)
);
CREATE INDEX ix_consentimientos_paciente ON consentimientos_privacidad (paciente_id);

-- Catálogo: el factor de actividad depende del nivel, no del paciente (3FN)
CREATE TABLE niveles_actividad (
  codigo           VARCHAR(20)  PRIMARY KEY,
  descripcion      VARCHAR(100) NOT NULL,
  factor_sugerido  NUMERIC(3,2) NOT NULL CHECK (factor_sugerido BETWEEN 1.00 AND 2.50),
  orden            SMALLINT     NOT NULL UNIQUE
);
-- Valores medios de los rangos de nivel de actividad física (PAL) de FAO/OMS/UNU (2004).
INSERT INTO niveles_actividad (codigo, descripcion, factor_sugerido, orden) VALUES
  ('SEDENTARIO', 'Sedentario o actividad ligera (PAL 1.40–1.69)', 1.55, 1),
  ('ACTIVO',     'Activo o moderadamente activo (PAL 1.70–1.99)', 1.85, 2),
  ('VIGOROSO',   'Vigoroso o vigorosamente activo (PAL 2.00–2.40)', 2.20, 3);

-- Relación 1:1 con llave primaria compartida: un expediente por paciente.
-- Se separa de pacientes porque contiene datos sensibles de salud.
CREATE TABLE expedientes (
  paciente_id                    BIGINT PRIMARY KEY,
  consultorio_id                 BIGINT NOT NULL,
  antecedentes_heredofamiliares  TEXT,
  antecedentes_patologicos       TEXT,
  medicamentos                   TEXT,
  habitos_alimentarios           TEXT,
  nivel_actividad                VARCHAR(20) REFERENCES niveles_actividad (codigo),
  objetivo                       VARCHAR(255),
  updated_at                     TIMESTAMPTZ NOT NULL DEFAULT now(),
  FOREIGN KEY (consultorio_id, paciente_id) REFERENCES pacientes (consultorio_id, id)
);

-- 1FN: las alergias son un dato multivaluado que el sistema usa (avisos en el
-- constructor de menús), por eso van en renglones y no en un texto.
CREATE TABLE alergias_paciente (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id  BIGINT       NOT NULL,
  paciente_id     BIGINT       NOT NULL,
  sustancia       VARCHAR(100) NOT NULL,
  tipo            VARCHAR(15)  NOT NULL CHECK (tipo IN ('ALERGIA', 'INTOLERANCIA')),
  observaciones   VARCHAR(255),
  FOREIGN KEY (consultorio_id, paciente_id) REFERENCES pacientes (consultorio_id, id),
  UNIQUE (paciente_id, sustancia)
);

-- =====================================================================
-- 4. AGENDA
-- =====================================================================
CREATE TABLE citas (
  id                       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id           BIGINT      NOT NULL,
  paciente_id              BIGINT      NOT NULL,
  nutriologo_id            BIGINT      NOT NULL,
  inicio                   TIMESTAMPTZ NOT NULL,
  fin                      TIMESTAMPTZ NOT NULL,
  estado                   VARCHAR(15) NOT NULL DEFAULT 'PROGRAMADA'
                           CHECK (estado IN ('PROGRAMADA', 'CONFIRMADA', 'ATENDIDA', 'CANCELADA', 'NO_ASISTIO')),
  motivo                   VARCHAR(255),
  recordatorio_enviado_en  TIMESTAMPTZ,
  created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK (fin > inicio AND fin - inicio <= INTERVAL '8 hours'),
  -- El paciente y el nutriólogo deben pertenecer al mismo consultorio que la cita
  FOREIGN KEY (consultorio_id, paciente_id)   REFERENCES pacientes   (consultorio_id, id),
  FOREIGN KEY (consultorio_id, nutriologo_id) REFERENCES nutriologos (consultorio_id, usuario_id),
  -- Un nutriólogo no puede tener dos citas vigentes empalmadas (protege también
  -- contra dos peticiones simultáneas que la validación del servicio no detecta)
  CONSTRAINT citas_sin_empalme EXCLUDE USING gist (
    nutriologo_id WITH =,
    tstzrange(inicio, fin) WITH &&
  ) WHERE (estado <> 'CANCELADA'),
  UNIQUE (id, paciente_id)          -- destino de la FK de consultas
);
CREATE INDEX ix_citas_agenda ON citas (consultorio_id, inicio);
CREATE INDEX ix_citas_paciente ON citas (paciente_id, inicio DESC);
CREATE INDEX ix_citas_recordatorio ON citas (inicio)
  WHERE recordatorio_enviado_en IS NULL AND estado IN ('PROGRAMADA', 'CONFIRMADA');

CREATE TABLE consultas (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id  BIGINT      NOT NULL,
  paciente_id     BIGINT      NOT NULL,
  nutriologo_id   BIGINT      NOT NULL,
  cita_id         BIGINT      UNIQUE,        -- una cita origina a lo más una consulta
  fecha           TIMESTAMPTZ NOT NULL DEFAULT now(),
  motivo          VARCHAR(255),
  notas           TEXT,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  FOREIGN KEY (consultorio_id, paciente_id)   REFERENCES pacientes   (consultorio_id, id),
  FOREIGN KEY (consultorio_id, nutriologo_id) REFERENCES nutriologos (consultorio_id, usuario_id),
  FOREIGN KEY (cita_id, paciente_id)          REFERENCES citas       (id, paciente_id),   -- la cita es del mismo paciente
  UNIQUE (consultorio_id, id),
  UNIQUE (id, paciente_id)          -- destino de la FK de planes_alimentacion (V2)
);
CREATE INDEX ix_consultas_historial ON consultas (paciente_id, fecha DESC);
CREATE INDEX ix_consultas_nutriologo ON consultas (nutriologo_id, fecha DESC);

-- 1:1 con la consulta (llave primaria compartida). El IMC NO se almacena: se calcula.
CREATE TABLE mediciones (
  consulta_id       BIGINT PRIMARY KEY,
  consultorio_id    BIGINT       NOT NULL,
  peso_kg           NUMERIC(5,2) NOT NULL CHECK (peso_kg > 0 AND peso_kg < 500),
  talla_cm          NUMERIC(4,1) NOT NULL CHECK (talla_cm BETWEEN 30 AND 250),
  cintura_cm        NUMERIC(4,1) CHECK (cintura_cm > 0),
  cadera_cm         NUMERIC(4,1) CHECK (cadera_cm > 0),
  porcentaje_grasa  NUMERIC(4,1) CHECK (porcentaje_grasa BETWEEN 0 AND 100),
  FOREIGN KEY (consultorio_id, consulta_id) REFERENCES consultas (consultorio_id, id)
);

-- =====================================================================
-- 5. BITÁCORA DE ACCESOS (NOM-024 y LFPDPPP)
--    Tabla particionada por mes: crece sin degradar las consultas recientes.
-- =====================================================================
CREATE TABLE bitacora_accesos (
  id              BIGINT GENERATED ALWAYS AS IDENTITY,
  ocurrido_en     TIMESTAMPTZ NOT NULL DEFAULT now(),
  usuario_id      BIGINT,                    -- sin FK: la bitácora es un registro histórico de solo inserción
  consultorio_id  BIGINT,
  accion          VARCHAR(40) NOT NULL,      -- LOGIN, CONSULTAR_EXPEDIENTE, EDITAR_PACIENTE, ...
  recurso         VARCHAR(40),
  recurso_id      BIGINT,
  resultado       VARCHAR(10) NOT NULL CHECK (resultado IN ('EXITO', 'DENEGADO', 'FALLIDO')),
  ip              INET,
  PRIMARY KEY (ocurrido_en, id)
) PARTITION BY RANGE (ocurrido_en);
CREATE TABLE bitacora_accesos_default PARTITION OF bitacora_accesos DEFAULT;
CREATE INDEX ix_bitacora_consultorio ON bitacora_accesos (consultorio_id, ocurrido_en DESC);

-- ---------------------------------------------------------------------
-- Triggers de updated_at
-- ---------------------------------------------------------------------
CREATE TRIGGER tg_consultorios_updated BEFORE UPDATE ON consultorios FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();
CREATE TRIGGER tg_usuarios_updated     BEFORE UPDATE ON usuarios     FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();
CREATE TRIGGER tg_nutriologos_updated  BEFORE UPDATE ON nutriologos  FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();
CREATE TRIGGER tg_pacientes_updated    BEFORE UPDATE ON pacientes    FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();
CREATE TRIGGER tg_expedientes_updated  BEFORE UPDATE ON expedientes  FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();
CREATE TRIGGER tg_citas_updated        BEFORE UPDATE ON citas        FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();
CREATE TRIGGER tg_consultas_updated    BEFORE UPDATE ON consultas    FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();
