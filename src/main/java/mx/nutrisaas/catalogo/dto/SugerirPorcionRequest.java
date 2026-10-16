package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Nutrientes por 100 g de un alimento y el subgrupo del SMAE en el que se quiere clasificar")
public record SugerirPorcionRequest(
        @NotNull(message = "Elige un subgrupo") Short subgrupoId,
        @DecimalMin(value = "0", message = "La energía no puede ser negativa")
                @DecimalMax(value = "900", message = "La energía por 100 g no puede pasar de 900 kcal")
                BigDecimal energiaKcal100g,
        @DecimalMin(value = "0", message = "Las proteínas no pueden ser negativas")
                @DecimalMax(value = "100", message = "Los nutrientes por 100 g no pueden pasar de 100 g")
                BigDecimal proteinaG100g,
        @DecimalMin(value = "0", message = "Los lípidos no pueden ser negativos")
                @DecimalMax(value = "100", message = "Los nutrientes por 100 g no pueden pasar de 100 g")
                BigDecimal lipidosG100g,
        @DecimalMin(value = "0", message = "Los hidratos no pueden ser negativos")
                @DecimalMax(value = "100", message = "Los nutrientes por 100 g no pueden pasar de 100 g")
                BigDecimal hidratosG100g,
        @Schema(description = "Gramos que el nutriólogo ya escribió; si viene, solo se evalúa la desviación de esa porción")
                @DecimalMin(value = "0.1", message = "Los gramos deben ser mayores a 0")
                @DecimalMax(value = "9999", message = "Los gramos son demasiados")
                BigDecimal gramos) {}
