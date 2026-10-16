package mx.nutrisaas.calculos.dominio;

import java.time.LocalDate;
import java.time.Period;

/** Años cumplidos a una fecha. La edad nunca se guarda. */
public final class CalculadoraEdad {

    private CalculadoraEdad() {}

    public static int aniosCumplidos(LocalDate fechaNacimiento, LocalDate fecha) {
        return Period.between(fechaNacimiento, fecha).getYears();
    }
}
