-- =====================================================================
-- NutriSaaS · V2 · Módulo nutricional: catálogo SMAE, planes de
-- alimentación y menús (Sprint 2: HU-14 a HU-21)
-- =====================================================================

-- ---------------------------------------------------------------------
-- Catálogo global del SMAE (no pertenece a ningún consultorio)
-- 3FN: el aporte nutrimental depende del SUBGRUPO, no de cada alimento.
-- ---------------------------------------------------------------------
CREATE TABLE grupos_alimento (
  id      SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  nombre  VARCHAR(60) NOT NULL UNIQUE,
  orden   SMALLINT    NOT NULL UNIQUE
);

CREATE TABLE subgrupos_alimento (
  id            SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  grupo_id      SMALLINT     NOT NULL REFERENCES grupos_alimento (id),
  nombre        VARCHAR(80)  NOT NULL,
  -- Valores publicados por equivalente. La energía se guarda porque el SMAE la
  -- redondea y no coincide exactamente con 4·P + 9·L + 4·HC (no es un dato derivado).
  energia_kcal  NUMERIC(5,1) NOT NULL CHECK (energia_kcal >= 0),
  proteina_g    NUMERIC(4,1) NOT NULL CHECK (proteina_g  >= 0),
  lipidos_g     NUMERIC(4,1) NOT NULL CHECK (lipidos_g   >= 0),
  hidratos_g    NUMERIC(4,1) NOT NULL CHECK (hidratos_g  >= 0),
  UNIQUE (grupo_id, nombre)
);

CREATE TABLE unidades_medida (
  id           SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  nombre       VARCHAR(40) NOT NULL UNIQUE,     -- taza, pieza, cucharadita...
  abreviatura  VARCHAR(10) NOT NULL UNIQUE
);

CREATE TABLE alimentos (
  id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  subgrupo_id   SMALLINT     NOT NULL REFERENCES subgrupos_alimento (id),
  nombre        VARCHAR(120) NOT NULL,
  cantidad      NUMERIC(6,2) NOT NULL CHECK (cantidad > 0),   -- cantidad que equivale a 1 equivalente
  unidad_id     SMALLINT     NOT NULL REFERENCES unidades_medida (id),
  peso_bruto_g  NUMERIC(6,1) CHECK (peso_bruto_g > 0),
  peso_neto_g   NUMERIC(6,1) CHECK (peso_neto_g  > 0),
  activo        BOOLEAN      NOT NULL DEFAULT true,
  UNIQUE (subgrupo_id, nombre),
  CHECK (peso_neto_g IS NULL OR peso_bruto_g IS NULL OR peso_neto_g <= peso_bruto_g)
);
CREATE INDEX ix_alimentos_nombre_trgm ON alimentos USING gin (lower(nombre) gin_trgm_ops);

CREATE TABLE tiempos_comida (
  codigo  VARCHAR(20) PRIMARY KEY,
  nombre  VARCHAR(40) NOT NULL UNIQUE,
  orden   SMALLINT    NOT NULL UNIQUE
);

-- ---------------------------------------------------------------------
-- Planes de alimentación
--   * Es plantilla si y solo si paciente_id es NULL (no se guarda una
--     columna es_plantilla: sería un dato derivado).
--   * Se guardan proteínas y lípidos; los hidratos se calculan como
--     100 − proteínas − lípidos (guardarlos sería una dependencia transitiva).
--   * factor_actividad y kcal_objetivo son decisiones clínicas que el
--     nutriólogo puede ajustar; no se derivan del expediente.
-- ---------------------------------------------------------------------
CREATE TABLE planes_alimentacion (
  id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  consultorio_id    BIGINT       NOT NULL REFERENCES consultorios (id),
  paciente_id       BIGINT,
  nutriologo_id     BIGINT       NOT NULL,
  consulta_id       BIGINT,                         -- consulta cuya medición sirvió de base
  nombre            VARCHAR(120) NOT NULL,
  formula_geb       VARCHAR(25)  NOT NULL
                    CHECK (formula_geb IN ('HARRIS_BENEDICT', 'HARRIS_BENEDICT_REVISADA', 'MIFFLIN_ST_JEOR')),
  factor_actividad  NUMERIC(3,2) NOT NULL CHECK (factor_actividad BETWEEN 1.00 AND 2.50),
  kcal_objetivo     NUMERIC(6,1) NOT NULL CHECK (kcal_objetivo BETWEEN 600 AND 6000),
  proteina_pct      NUMERIC(4,1) NOT NULL CHECK (proteina_pct > 0),
  lipidos_pct       NUMERIC(4,1) NOT NULL CHECK (lipidos_pct  > 0),
  vigente_desde     DATE,
  vigente_hasta     DATE,
  created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CHECK (proteina_pct + lipidos_pct < 100),
  CHECK (vigente_hasta IS NULL OR vigente_hasta >= vigente_desde),
  -- Una plantilla no tiene paciente, consulta base ni vigencia
  CHECK (paciente_id IS NOT NULL OR (consulta_id IS NULL AND vigente_desde IS NULL)),
  FOREIGN KEY (consultorio_id, paciente_id)   REFERENCES pacientes   (consultorio_id, id),
  FOREIGN KEY (consultorio_id, nutriologo_id) REFERENCES nutriologos (consultorio_id, usuario_id),
  FOREIGN KEY (consulta_id, paciente_id)      REFERENCES consultas   (id, paciente_id),
  UNIQUE (consultorio_id, id),
  -- Un paciente tiene a lo más un plan vigente en cada fecha
  CONSTRAINT planes_un_vigente EXCLUDE USING gist (
    paciente_id WITH =,
    daterange(vigente_desde, vigente_hasta, '[]') WITH &&
  ) WHERE (paciente_id IS NOT NULL AND vigente_desde IS NOT NULL)
);
CREATE INDEX ix_planes_paciente ON planes_alimentacion (paciente_id, vigente_desde DESC);
CREATE INDEX ix_planes_plantillas ON planes_alimentacion (consultorio_id) WHERE paciente_id IS NULL;
CREATE INDEX ix_planes_nutriologo ON planes_alimentacion (nutriologo_id);
CREATE INDEX ix_planes_consulta ON planes_alimentacion (consulta_id) WHERE consulta_id IS NOT NULL;

-- Equivalentes por subgrupo y tiempo de comida (relación M:N plan–subgrupo).
-- Llave natural compuesta: el número de equivalentes depende de los tres atributos (2FN).
CREATE TABLE distribucion_equivalentes (
  consultorio_id  BIGINT       NOT NULL,
  plan_id         BIGINT       NOT NULL,
  tiempo_comida   VARCHAR(20)  NOT NULL REFERENCES tiempos_comida (codigo),
  subgrupo_id     SMALLINT     NOT NULL REFERENCES subgrupos_alimento (id),
  equivalentes    NUMERIC(4,1) NOT NULL CHECK (equivalentes > 0),
  PRIMARY KEY (plan_id, tiempo_comida, subgrupo_id),
  FOREIGN KEY (consultorio_id, plan_id) REFERENCES planes_alimentacion (consultorio_id, id) ON DELETE CASCADE
);

-- Menú concreto: qué alimento y cuántos equivalentes en cada día y tiempo de comida.
CREATE TABLE menu_alimentos (
  consultorio_id  BIGINT       NOT NULL,
  plan_id         BIGINT       NOT NULL,
  dia_semana      SMALLINT     NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),
  tiempo_comida   VARCHAR(20)  NOT NULL REFERENCES tiempos_comida (codigo),
  alimento_id     BIGINT       NOT NULL REFERENCES alimentos (id),
  equivalentes    NUMERIC(4,1) NOT NULL CHECK (equivalentes > 0),
  PRIMARY KEY (plan_id, dia_semana, tiempo_comida, alimento_id),
  FOREIGN KEY (consultorio_id, plan_id) REFERENCES planes_alimentacion (consultorio_id, id) ON DELETE CASCADE
);
CREATE INDEX ix_menu_alimento ON menu_alimentos (alimento_id);
CREATE INDEX ix_distribucion_subgrupo ON distribucion_equivalentes (subgrupo_id);

CREATE TRIGGER tg_planes_updated BEFORE UPDATE ON planes_alimentacion FOR EACH ROW EXECUTE FUNCTION fn_actualizar_updated_at();

-- ---------------------------------------------------------------------
-- Datos semilla
-- ---------------------------------------------------------------------
INSERT INTO tiempos_comida (codigo, nombre, orden) VALUES
  ('DESAYUNO', 'Desayuno', 1),
  ('COLACION_MATUTINA', 'Colación matutina', 2),
  ('COMIDA', 'Comida', 3),
  ('COLACION_VESPERTINA', 'Colación vespertina', 4),
  ('CENA', 'Cena', 5);

INSERT INTO grupos_alimento (nombre, orden) VALUES
  ('Verduras', 1), ('Frutas', 2), ('Cereales y tubérculos', 3), ('Leguminosas', 4),
  ('Alimentos de origen animal', 5), ('Leche', 6), ('Aceites y grasas', 7), ('Azúcares', 8);

-- Aporte promedio por equivalente: SMAE, 4.ª ed. (Pérez Lizaur et al., 2014)
INSERT INTO subgrupos_alimento (grupo_id, nombre, energia_kcal, proteina_g, lipidos_g, hidratos_g)
SELECT g.id, v.nombre, v.kcal, v.p, v.l, v.hc
FROM (VALUES
  ('Verduras',                   'Verduras',                       25,  2, 0,  4),
  ('Frutas',                     'Frutas',                         60,  0, 0, 15),
  ('Cereales y tubérculos',      'Cereales sin grasa',             70,  2, 0, 15),
  ('Cereales y tubérculos',      'Cereales con grasa',            115,  2, 5, 15),
  ('Leguminosas',                'Leguminosas',                   120,  8, 1, 20),
  ('Alimentos de origen animal', 'Muy bajo aporte de grasa',       40,  7, 1,  0),
  ('Alimentos de origen animal', 'Bajo aporte de grasa',           55,  7, 3,  0),
  ('Alimentos de origen animal', 'Moderado aporte de grasa',       75,  7, 5,  0),
  ('Alimentos de origen animal', 'Alto aporte de grasa',          100,  7, 8,  0),
  ('Leche',                      'Leche descremada',               95,  9, 2, 12),
  ('Leche',                      'Leche semidescremada',          110,  9, 4, 12),
  ('Leche',                      'Leche entera',                  150,  9, 8, 12),
  ('Leche',                      'Leche con azúcar',              200,  8, 5, 30),
  ('Aceites y grasas',           'Aceites y grasas sin proteína',  45,  0, 5,  0),
  ('Aceites y grasas',           'Aceites y grasas con proteína',  70,  3, 5,  3),
  ('Azúcares',                   'Azúcares sin grasa',             40,  0, 0, 10),
  ('Azúcares',                   'Azúcares con grasa',             85,  0, 5, 10)
) AS v(grupo, nombre, kcal, p, l, hc)
JOIN grupos_alimento g ON g.nombre = v.grupo;

INSERT INTO unidades_medida (nombre, abreviatura) VALUES
  ('pieza', 'pza'), ('taza', 'tz'), ('cucharada', 'cda'), ('cucharadita', 'cdita'),
  ('gramo', 'g'), ('mililitro', 'ml'), ('rebanada', 'reb');
-- El catálogo de alimentos del SMAE se carga en una migración aparte (V2_1__carga_alimentos_smae.sql)
-- una vez revisado el uso de su contenido con la editorial.
