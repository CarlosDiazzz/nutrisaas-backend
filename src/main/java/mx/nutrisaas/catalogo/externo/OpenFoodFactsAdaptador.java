package mx.nutrisaas.catalogo.externo;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Optional;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Open Food Facts (https://openfoodfacts.github.io/openfoodfacts-server/api/). Licencia ODbL: hay que citar la fuente.
 * Exige un User-Agent propio con un contacto y tiene límites estrictos, por eso solo se consulta un producto por
 * código de barras, nunca mientras el usuario escribe, y no se implementa búsqueda por texto.
 */
@Component
public class OpenFoodFactsAdaptador implements FuenteAlimentosExterna {

    private static final String ATRIBUCION = "Open Food Facts (ODbL)";
    private static final String CAMPOS = "code,product_name,brands,nutriments";
    private static final int ESCALA_NUTRIENTES = 2;
    private static final BigDecimal KJ_POR_KCAL = new BigDecimal("4.184");

    private final ExternoProperties.OpenFoodFacts configuracion;
    private final RestClient cliente;
    private final ProtectorExterno protector;

    public OpenFoodFactsAdaptador(ExternoProperties propiedades) {
        this.configuracion = propiedades.openFoodFacts();
        this.cliente = ClienteHttpExterno.crear(configuracion.url(), configuracion.tiempoMaximoMs());
        this.protector = ProtectorExterno.crear("open-food-facts", configuracion.limitePorMinuto(), Duration.ofMinutes(1));
    }

    /** Cierra el cortacircuitos de esta fuente y borra su historial de fallas. */
    public void reiniciarProteccion() {
        protector.reiniciar();
    }

    @Override
    public FuenteAlimento fuente() {
        return FuenteAlimento.OPEN_FOOD_FACTS;
    }

    @Override
    public boolean estaConfigurada() {
        return configuracion.contacto() != null && !configuracion.contacto().isBlank();
    }

    @Override
    public boolean admiteBusquedaPorTexto() {
        return false;
    }

    @Override
    public String atribucion() {
        return ATRIBUCION;
    }

    @Override
    public PaginaExterna buscar(String texto, int pagina) {
        throw new UnsupportedOperationException("Open Food Facts se consulta por código de barras");
    }

    @Override
    public Optional<AlimentoExterno> obtener(String codigoDeBarras) {
        return protector.ejecutar(() -> ClienteHttpExterno.traducirErrores("Open Food Facts", () -> {
            try {
                JsonNode respuesta = cliente.get()
                        .uri(uri -> uri.path("/api/v2/product/{codigo}.json").queryParam("fields", CAMPOS).build(codigoDeBarras))
                        .header(HttpHeaders.USER_AGENT, "NutriSaaS/0.2 (" + configuracion.contacto() + ")")
                        .retrieve()
                        .body(JsonNode.class);
                // Un código inválido responde 200 con status 0; uno desconocido, 404.
                if (respuesta.path("status").asInt() != 1) {
                    return Optional.empty();
                }
                return Optional.of(aAlimentoExterno(respuesta.path("product")));
            } catch (HttpClientErrorException.NotFound ex) {
                return Optional.empty();
            }
        }));
    }

    private AlimentoExterno aAlimentoExterno(JsonNode producto) {
        JsonNode nutrientes = producto.path("nutriments");
        BigDecimal proteina = numero(nutrientes, "proteins_100g");
        BigDecimal lipidos = numero(nutrientes, "fat_100g");
        BigDecimal hidratos = numero(nutrientes, "carbohydrates_100g");
        return new AlimentoExterno(
                FuenteAlimento.OPEN_FOOD_FACTS,
                producto.path("code").asText(),
                producto.path("product_name").asText(),
                textoONulo(producto.path("brands")),
                energiaKcal(nutrientes, proteina, lipidos, hidratos),
                proteina,
                lipidos,
                hidratos);
    }

    /** {@code energy-kcal_100g}; si falta, {@code energy_100g} (kJ) convertido; y si tampoco, Atwater 4/9/4. */
    private BigDecimal energiaKcal(JsonNode nutrientes, BigDecimal proteina, BigDecimal lipidos, BigDecimal hidratos) {
        BigDecimal kcal = numero(nutrientes, "energy-kcal_100g");
        if (kcal != null) {
            return kcal;
        }
        BigDecimal kj = numero(nutrientes, "energy_100g");
        if (kj != null) {
            return kj.divide(KJ_POR_KCAL, 2, RoundingMode.HALF_UP);
        }
        if (proteina == null && lipidos == null && hidratos == null) {
            return null;
        }
        return cero(proteina).multiply(BigDecimal.valueOf(4))
                .add(cero(lipidos).multiply(BigDecimal.valueOf(9)))
                .add(cero(hidratos).multiply(BigDecimal.valueOf(4)));
    }

    private static BigDecimal numero(JsonNode nutrientes, String campo) {
        JsonNode valor = nutrientes.path(campo);
        return valor.isNumber() ? valor.decimalValue().setScale(ESCALA_NUTRIENTES, RoundingMode.HALF_UP) : null;
    }

    private static String textoONulo(JsonNode nodo) {
        return nodo.isMissingNode() || nodo.isNull() || nodo.asText().isBlank() ? null : nodo.asText();
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
