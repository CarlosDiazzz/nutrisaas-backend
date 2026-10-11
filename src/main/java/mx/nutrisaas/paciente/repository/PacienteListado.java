package mx.nutrisaas.paciente.repository;

import java.time.Instant;
import java.time.LocalDate;

/** Renglón del listado de pacientes, con la fecha de su última consulta. */
public record PacienteListado(
        Long id,
        String nombre,
        String primerApellido,
        String segundoApellido,
        LocalDate fechaNacimiento,
        String sexo,
        String telefono,
        Instant fechaBaja,
        Instant ultimaConsulta) {

    public boolean estaActivo() {
        return fechaBaja == null;
    }

    public String nombreCompleto() {
        return segundoApellido == null || segundoApellido.isBlank()
                ? nombre + " " + primerApellido
                : nombre + " " + primerApellido + " " + segundoApellido;
    }
}
