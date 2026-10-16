package mx.nutrisaas.catalogo.externo;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * USDA FoodData Central (https://fdc.nal.usda.gov/api-guide). Datos de dominio público (CC0); se pide citar la fuente.
 *
 * <p>Los nutrientes se identifican por su <b>número</b> de nutriente de FoodData Central, no por el nombre (que
 * viene en inglés y puede variar). La llave va en el encabezado {@code X-Api-Key} para que no aparezca en URLs ni en logs.
 */
@Component
public class UsdaFdcAdaptador implements FuenteAlimentosExterna {

    /** Energía en kcal (SR Legacy). La energía en kJ es la 268 y se ignora. */
    static final String NUTRIENTE_ENERGIA_KCAL = "208";
    /** Energía en kcal con factores generales de Atwater (Foundation Foods no publica la 208). */
    static final String NUTRIENTE_ENERGIA_ATWATER_GENERAL = "957";
    /** Energía en kcal con factores específicos de Atwater. */
    static final String NUTRIENTE_ENERGIA_ATWATER_ESPECIFICA = "958";
    /** Proteína (g). */
    static final String NUTRIENTE_PROTEINA = "203";
    /** Lípidos totales, "Total lipid (fat)" (g). */
    static final String NUTRIENTE_LIPIDOS = "204";
    /** Hidratos de carbono por diferencia, "Carbohydrate, by difference" (g). */
    static final String NUTRIENTE_HIDRATOS = "205";

    private static final String ATRIBUCION = "Datos: USDA FoodData Central";
    private static final String UNIDAD_KCAL = "KCAL";
    /** Las columnas de nutrientes son NUMERIC(6,2); el detalle de USDA trae hasta 7 decimales. */
    private static final int ESCALA_NUTRIENTES = 2;

    private final ExternoProperties.Usda configuracion;
    private final RestClient cliente;
    private final ProtectorExterno protector;

    public UsdaFdcAdaptador(ExternoProperties propiedades) {
        this.configuracion = propiedades.usda();
        this.cliente = ClienteHttpExterno.crear(configuracion.url(), configuracion.tiempoMaximoMs());
        this.protector = ProtectorExterno.crear("usda-fdc", configuracion.limitePorHora(), Duration.ofHours(1));
    }

    /** Cierra el cortacircuitos de esta fuente y borra su historial de fallas. */
    public void reiniciarProteccion() {
        protector.reiniciar();
    }

    @Override
    public FuenteAlimento fuente() {
        return FuenteAlimento.USDA_FDC;
    }

    @Override
    public boolean estaConfigurada() {
        return configuracion.apiKey() != null && !configuracion.apiKey().isBlank();
    }

    @Override
    public boolean admiteBusquedaPorTexto() {
        return true;
    }

    @Override
    public String atribucion() {
        return ATRIBUCION;
    }

    @Override
    public PaginaExterna buscar(String texto, int pagina) {
        JsonNode respuesta = protector.ejecutar(() -> ClienteHttpExterno.traducirErrores("USDA FoodData Central", () ->
                cliente.get()
                        .uri(uri -> uri.path("/foods/search")
                                .queryParam("query", texto)
                                .queryParam("dataType", configuracion.tiposDeDatos())
                                .queryParam("pageSize", configuracion.tamanoDePagina())
                                .queryParam("pageNumber", pagina + 1)
                                .build())
                        .header("X-Api-Key", configuracion.apiKey())
                        .retrieve()
                        .body(JsonNode.class)));
        List<AlimentoExterno> alimentos = new ArrayList<>();
        for (JsonNode alimento : respuesta.path("foods")) {
            alimentos.add(aAlimentoExterno(alimento));
        }
        return new PaginaExterna(
                alimentos, pagina, respuesta.path("totalHits").asLong(), respuesta.path("totalPages").asInt());
    }

    @Override
    public Optional<AlimentoExterno> obtener(String idExterno) {
        return protector.ejecutar(() -> ClienteHttpExterno.traducirErrores("USDA FoodData Central", () -> {
            try {
                JsonNode alimento = cliente.get()
                        .uri("/food/{fdcId}", idExterno)
                        .header("X-Api-Key", configuracion.apiKey())
                        .retrieve()
                        .body(JsonNode.class);
                return Optional.of(aAlimentoExterno(alimento));
            } catch (HttpClientErrorException.NotFound ex) {
                return Optional.empty();
            }
        }));
    }

    private AlimentoExterno aAlimentoExterno(JsonNode alimento) {
        BigDecimal proteina = nutriente(alimento, NUTRIENTE_PROTEINA);
        BigDecimal lipidos = nutriente(alimento, NUTRIENTE_LIPIDOS);
        BigDecimal hidratos = nutriente(alimento, NUTRIENTE_HIDRATOS);
        return new AlimentoExterno(
                FuenteAlimento.USDA_FDC,
                alimento.path("fdcId").asText(),
                alimento.path("description").asText(),
                textoONulo(alimento.path("brandOwner")),
                energia(alimento, proteina, lipidos, hidratos),
                proteina,
                lipidos,
                hidratos);
    }

    /** Energía en kcal: la 208; si falta, la de Atwater (957, luego 958); y si tampoco, 4·P + 9·L + 4·HC. */
    private BigDecimal energia(JsonNode alimento, BigDecimal proteina, BigDecimal lipidos, BigDecimal hidratos) {
        for (String numero :
                List.of(NUTRIENTE_ENERGIA_KCAL, NUTRIENTE_ENERGIA_ATWATER_GENERAL, NUTRIENTE_ENERGIA_ATWATER_ESPECIFICA)) {
            BigDecimal energia = nutriente(alimento, numero);
            if (energia != null) {
                return energia;
            }
        }
        if (proteina == null && lipidos == null && hidratos == null) {
            return null;
        }
        return cero(proteina).multiply(BigDecimal.valueOf(4))
                .add(cero(lipidos).multiply(BigDecimal.valueOf(9)))
                .add(cero(hidratos).multiply(BigDecimal.valueOf(4)));
    }

    /**
     * Valor de un nutriente por número. La búsqueda lo entrega como {@code nutrientNumber}/{@code value} y el
     * detalle como {@code nutrient.number}/{@code amount}; se aceptan ambos formatos. Solo cuenta si la unidad
     * es gramos (o kcal en la energía).
     */
    private BigDecimal nutriente(JsonNode alimento, String numero) {
        for (JsonNode nutriente : alimento.path("foodNutrients")) {
            String numeroDelNutriente = nutriente.has("nutrientNumber")
                    ? nutriente.path("nutrientNumber").asText()
                    : nutriente.path("nutrient").path("number").asText();
            if (!numero.equals(numeroDelNutriente)) {
                continue;
            }
            JsonNode valor = nutriente.has("value") ? nutriente.path("value") : nutriente.path("amount");
            if (!valor.isNumber()) {
                return null;
            }
            String unidad = nutriente.has("unitName")
                    ? nutriente.path("unitName").asText()
                    : nutriente.path("nutrient").path("unitName").asText();
            boolean esEnergia = numero.equals(NUTRIENTE_ENERGIA_KCAL)
                    || numero.equals(NUTRIENTE_ENERGIA_ATWATER_GENERAL)
                    || numero.equals(NUTRIENTE_ENERGIA_ATWATER_ESPECIFICA);
            if (esEnergia && !UNIDAD_KCAL.equalsIgnoreCase(unidad)) {
                return null;
            }
            return valor.decimalValue().setScale(ESCALA_NUTRIENTES, RoundingMode.HALF_UP);
        }
        return null;
    }

    private static String textoONulo(JsonNode nodo) {
        return nodo.isMissingNode() || nodo.isNull() || nodo.asText().isBlank() ? null : nodo.asText();
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

}
