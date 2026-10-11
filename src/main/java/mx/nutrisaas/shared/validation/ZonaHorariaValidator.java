package mx.nutrisaas.shared.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.ZoneId;

public class ZonaHorariaValidator implements ConstraintValidator<ZonaHoraria, String> {

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext contexto) {
        return valor == null || ZoneId.getAvailableZoneIds().contains(valor);
    }
}
