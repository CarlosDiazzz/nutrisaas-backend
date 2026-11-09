package mx.nutrisaas.suscripciones.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Lo que se sabe de la suscripción de un consultorio en un día. Es un valor calculado: no se guarda.
 *
 * @param precioPactado precio mensual pactado en el periodo vigente ({@code null} si no hay); el ingreso recurrente suma este
 *     valor, no el precio actual del plan
 * @param venceElPeriodo último día con servicio del periodo vigente en sí; {@code vence} mira toda la cadena de periodos
 *     contiguos, y este solo el periodo que rige hoy ({@code null} si no hay)
 * @param inicio primer día del periodo vigente ({@code null} si no hay periodo vigente)
 * @param vence último día con servicio de la cadena de periodos contiguos ({@code null} si nunca tuvo periodos)
 * @param diasRestantes días que faltan para el primer día sin servicio; 0 si no hay periodo vigente
 * @param hoy el día en la zona horaria del consultorio con el que se calculó
 */
public record EstadoSuscripcion(
        Long consultorioId,
        SituacionSuscripcion situacion,
        Short planId,
        String planNombre,
        BigDecimal precioMensual,
        Integer maxPacientes,
        Integer maxNutriologos,
        boolean esPrueba,
        BigDecimal precioPactado,
        LocalDate inicio,
        LocalDate venceElPeriodo,
        LocalDate vence,
        long diasRestantes,
        LocalDate hoy) {

    /** El plan ya no existe en el estado (consultorio sin periodos). */
    public boolean tienePlan() {
        return planId != null;
    }
}
