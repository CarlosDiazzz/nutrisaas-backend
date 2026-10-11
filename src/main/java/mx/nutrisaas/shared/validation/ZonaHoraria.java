package mx.nutrisaas.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** El texto debe ser un identificador de zona horaria IANA, por ejemplo {@code America/Mexico_City}. */
@Documented
@Constraint(validatedBy = ZonaHorariaValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ZonaHoraria {

    String message() default "La zona horaria no es válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
