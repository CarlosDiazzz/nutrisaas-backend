package mx.nutrisaas.progreso.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Un peso con su fecha en la zona del consultorio y quién lo capturó. */
public record PesoRegistrado(BigDecimal pesoKg, LocalDate fecha, Origen origen) {

    public enum Origen {
        CONSULTA,
        PACIENTE
    }
}
