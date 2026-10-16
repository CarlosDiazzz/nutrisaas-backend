package mx.nutrisaas.consulta.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Peso y talla de una consulta, para los cálculos nutricionales de otros módulos.
 *
 * @param consultaId consulta de la que sale la medición
 * @param fecha cuándo se midió
 */
public record MedicionParaCalculo(Long consultaId, Instant fecha, BigDecimal pesoKg, BigDecimal tallaCm) {}
