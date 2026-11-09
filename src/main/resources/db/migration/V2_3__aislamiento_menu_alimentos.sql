-- =====================================================================
-- NutriSaaS · V2_3 · Aislamiento de alimentos en los menús (HU-22)
--
-- menu_alimentos solo puede usar alimentos del catálogo global (SMAE) o del
-- mismo consultorio que el plan. El servicio ya lo valida; este disparador
-- lo garantiza en la base (defensa en profundidad), porque la llave foránea
-- a alimentos(id) no conoce el consultorio. No se edita V2.
-- =====================================================================

CREATE FUNCTION fn_validar_alimento_del_consultorio() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM alimentos a
    WHERE a.id = NEW.alimento_id
      AND (a.consultorio_id IS NULL OR a.consultorio_id = NEW.consultorio_id)
  ) THEN
    RAISE EXCEPTION 'El alimento % no está disponible para el consultorio %', NEW.alimento_id, NEW.consultorio_id
      USING ERRCODE = 'check_violation', CONSTRAINT = 'menu_alimentos_alimento_del_consultorio';
  END IF;
  RETURN NEW;
END;
$$;

CREATE TRIGGER tg_menu_alimentos_aislamiento
  BEFORE INSERT OR UPDATE OF consultorio_id, alimento_id ON menu_alimentos
  FOR EACH ROW EXECUTE FUNCTION fn_validar_alimento_del_consultorio();
