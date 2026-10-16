-- =====================================================================
-- NutriSaaS · V2_2 · Alimentos importados y propios del consultorio (HU-22)
--
-- `alimentos` pasa de ser solo el catálogo global del SMAE a ser el catálogo
-- global MÁS las extensiones de cada consultorio (alimentos importados de
-- bases abiertas o capturados a mano). Por eso consultorio_id es nulo en esta
-- tabla: NULL = catálogo global (SMAE); con valor = pertenece a ese consultorio.
-- No se edita V2.
-- =====================================================================

ALTER TABLE alimentos
  ADD COLUMN consultorio_id      BIGINT REFERENCES consultorios (id),
  ADD COLUMN fuente              VARCHAR(20) NOT NULL DEFAULT 'SMAE'
             CHECK (fuente IN ('SMAE', 'USDA_FDC', 'OPEN_FOOD_FACTS', 'PROPIO')),
  ADD COLUMN fuente_id           VARCHAR(40),          -- fdcId de USDA o código de barras de Open Food Facts
  -- Nutrientes por 100 g tal como los publica la fuente: atributos del alimento, no datos derivados.
  ADD COLUMN energia_kcal_100g   NUMERIC(6,2) CHECK (energia_kcal_100g  >= 0),
  ADD COLUMN proteina_g_100g     NUMERIC(6,2) CHECK (proteina_g_100g    >= 0),
  ADD COLUMN lipidos_g_100g      NUMERIC(6,2) CHECK (lipidos_g_100g     >= 0),
  ADD COLUMN hidratos_g_100g     NUMERIC(6,2) CHECK (hidratos_g_100g    >= 0),
  ADD COLUMN importado_en        TIMESTAMPTZ,
  -- Lo importado siempre trae su identificador externo
  ADD CONSTRAINT alimentos_importado_con_id_externo
      CHECK (fuente IN ('SMAE', 'PROPIO') OR fuente_id IS NOT NULL),
  -- Solo el catálogo SMAE es global; todo lo demás pertenece a un consultorio
  ADD CONSTRAINT alimentos_global_solo_smae
      CHECK ((fuente = 'SMAE') = (consultorio_id IS NULL));

COMMENT ON COLUMN alimentos.consultorio_id IS
  'NULL = catálogo global del SMAE. Con valor: alimento importado o propio de ese consultorio (catálogo global + extensiones por consultorio).';

-- El nombre es único dentro de un subgrupo y de su ámbito: el global (consultorio NULL) o cada consultorio.
-- NULLS NOT DISTINCT (PostgreSQL 15+) hace que dos alimentos globales con el mismo nombre también choquen.
ALTER TABLE alimentos DROP CONSTRAINT alimentos_subgrupo_id_nombre_key;
CREATE UNIQUE INDEX ux_alimentos_nombre
  ON alimentos (consultorio_id, subgrupo_id, nombre) NULLS NOT DISTINCT;

-- Un consultorio no importa dos veces el mismo alimento externo. Es parcial porque los alimentos
-- del SMAE y los propios no tienen fuente_id; los importados siempre pertenecen a un consultorio.
CREATE UNIQUE INDEX ux_alimentos_fuente_externa
  ON alimentos (consultorio_id, fuente, fuente_id) WHERE fuente_id IS NOT NULL;

CREATE INDEX ix_alimentos_consultorio ON alimentos (consultorio_id);
