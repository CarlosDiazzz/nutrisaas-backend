-- DATOS DE DESARROLLO. Porciones aproximadas; verificar contra el SMAE impreso antes de producción.
-- Solo se carga en los perfiles dev y test (spring.flyway.locations incluye classpath:db/dev).
-- Cada alimento equivale a UN equivalente de su subgrupo. Los ids se resuelven por nombre.
INSERT INTO alimentos (subgrupo_id, nombre, cantidad, unidad_id, peso_bruto_g, peso_neto_g)
SELECT s.id, v.nombre, v.cantidad, u.id, v.bruto, v.neto
FROM (VALUES
  -- Verduras
  ('Verduras', 'Jitomate',                          1.00, 'pieza',  130.0, 120.0),
  ('Verduras', 'Brócoli cocido',                    0.50, 'taza',    92.0,  92.0),
  ('Verduras', 'Zanahoria cruda picada',            0.50, 'taza',    60.0,  55.0),
  ('Verduras', 'Lechuga',                           2.00, 'taza',    70.0,  70.0),
  -- Frutas
  ('Frutas', 'Manzana',                             1.00, 'pieza',  140.0, 106.0),
  ('Frutas', 'Papaya picada',                       1.00, 'taza',   150.0, 140.0),
  ('Frutas', 'Plátano',                             0.50, 'pieza',   70.0,  45.0),
  ('Frutas', 'Naranja',                             2.00, 'pieza',  250.0, 170.0),
  -- Cereales sin grasa
  ('Cereales sin grasa', 'Tortilla de maíz',        1.00, 'pieza',   30.0,  30.0),
  ('Cereales sin grasa', 'Bolillo sin migajón',     0.50, 'pieza',   25.0,  25.0),
  ('Cereales sin grasa', 'Avena en hojuelas',       0.33, 'taza',    20.0,  20.0),
  ('Cereales sin grasa', 'Arroz cocido',            0.50, 'taza',    95.0,  95.0),
  ('Cereales sin grasa', 'Pan de caja integral',    1.00, 'rebanada', 30.0, 30.0),
  -- Cereales con grasa
  ('Cereales con grasa', 'Tortilla de harina',      1.00, 'pieza',   35.0,  35.0),
  ('Cereales con grasa', 'Galletas saladas',        4.00, 'pieza',   25.0,  25.0),
  -- Leguminosas
  ('Leguminosas', 'Frijoles cocidos',               0.50, 'taza',    86.0,  86.0),
  ('Leguminosas', 'Lentejas cocidas',               0.50, 'taza',    90.0,  90.0),
  ('Leguminosas', 'Garbanzo cocido',                0.50, 'taza',    85.0,  85.0),
  -- Origen animal
  ('Muy bajo aporte de grasa', 'Pechuga de pollo sin piel', 30.00, 'gramo', 40.0, 30.0),
  ('Muy bajo aporte de grasa', 'Atún en agua',      0.33, 'taza',    35.0,  30.0),
  ('Muy bajo aporte de grasa', 'Clara de huevo',    2.00, 'pieza',   66.0,  66.0),
  ('Bajo aporte de grasa', 'Queso panela',          40.00, 'gramo',  40.0,  40.0),
  ('Bajo aporte de grasa', 'Filete de pescado blanco', 40.00, 'gramo', 50.0, 40.0),
  ('Moderado aporte de grasa', 'Huevo entero',      1.00, 'pieza',   55.0,  50.0),
  ('Moderado aporte de grasa', 'Carne molida de res', 30.00, 'gramo', 30.0, 30.0),
  ('Alto aporte de grasa', 'Queso manchego',        30.00, 'gramo',  30.0,  30.0),
  ('Alto aporte de grasa', 'Chorizo',               30.00, 'gramo',  30.0,  30.0),
  -- Leche
  ('Leche descremada', 'Leche descremada',          1.00, 'taza',   240.0, 240.0),
  ('Leche semidescremada', 'Leche semidescremada',  1.00, 'taza',   240.0, 240.0),
  ('Leche entera', 'Leche entera',                  1.00, 'taza',   240.0, 240.0),
  ('Leche con azúcar', 'Leche con chocolate',       0.75, 'taza',   180.0, 180.0),
  -- Aceites y grasas
  ('Aceites y grasas sin proteína', 'Aceite vegetal', 1.00, 'cucharadita', 5.0, 5.0),
  ('Aceites y grasas sin proteína', 'Aguacate',     0.33, 'pieza',   45.0,  30.0),
  ('Aceites y grasas con proteína', 'Almendras',    10.00, 'pieza',  12.0,  10.0),
  ('Aceites y grasas con proteína', 'Cacahuate',    14.00, 'pieza',  14.0,  14.0),
  -- Azúcares
  ('Azúcares sin grasa', 'Azúcar refinada',         2.00, 'cucharadita', 10.0, 10.0),
  ('Azúcares sin grasa', 'Miel de abeja',           2.00, 'cucharadita', 14.0, 14.0),
  ('Azúcares con grasa', 'Chocolate amargo',        15.00, 'gramo',  15.0,  15.0)
) AS v(subgrupo, nombre, cantidad, unidad, bruto, neto)
JOIN subgrupos_alimento s ON s.nombre = v.subgrupo
JOIN unidades_medida u ON u.nombre = v.unidad;
