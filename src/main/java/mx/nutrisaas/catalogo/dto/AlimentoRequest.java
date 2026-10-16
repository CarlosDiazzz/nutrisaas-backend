package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;

@Schema(description = "Alimento que el consultorio importa de una base abierta o captura a mano")
public record AlimentoRequest(
        @Schema(description = "USDA_FDC, OPEN_FOOD_FACTS o PROPIO. Al editar se ignora: el origen no cambia") FuenteAlimento fuente,
        @Schema(description = "fdcId o código de barras; obligatorio al importar, no se envía en PROPIO", example = "1750340")
                @Size(max = 40, message = "El identificador es demasiado largo")
                String fuenteId,
        @Schema(description = "Nombre en español", example = "Manzana Fuji")
                @NotBlank(message = "El nombre es obligatorio")
                @Size(max = 120, message = "El nombre puede tener hasta 120 caracteres")
                String nombre,
        @NotNull(message = "Elige un subgrupo") Short subgrupoId,
        @Schema(description = "Gramos que equivalen a UN equivalente del subgrupo", example = "108.7")
                @NotNull(message = "Indica los gramos de un equivalente")
                @DecimalMin(value = "0.1", message = "Los gramos deben ser mayores a 0")
                @DecimalMax(value = "9999", message = "Los gramos son demasiados")
                BigDecimal gramosEquivalente,
        @Schema(description = "Medida casera opcional: cuántas unidades equivalen (1 pieza, 2 cucharadas…)")
                @DecimalMin(value = "0.01", message = "La cantidad debe ser mayor a 0")
                @DecimalMax(value = "9999", message = "La cantidad es demasiado grande")
                BigDecimal medidaCantidad,
        @Schema(description = "Unidad de la medida casera; sin ella se usa gramos") Short medidaUnidadId,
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
                BigDecimal hidratosG100g) {}
