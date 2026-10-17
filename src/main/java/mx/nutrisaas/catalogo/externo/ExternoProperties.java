package mx.nutrisaas.catalogo.externo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuración de las fuentes externas ({@code nutrisaas.externo.*}). */
@ConfigurationProperties(prefix = "nutrisaas.externo")
public record ExternoProperties(Usda usda, OpenFoodFacts openFoodFacts) {

    /**
     * @param apiKey llave de data.gov; vacía = fuente no configurada
     * @param limitePorHora peticiones por hora que se permiten (por debajo del límite oficial de 1,000)
     * @param tiposDeDatos tipos de datos de FoodData Central, separados por coma
     */
    public record Usda(
            String url, String apiKey, int tiempoMaximoMs, int limitePorHora, String tiposDeDatos, int tamanoDePagina) {}

    /**
     * @param contacto correo o URL de contacto que va en el User-Agent; vacío = fuente no configurada
     * @param limitePorMinuto consultas de producto por minuto (por debajo del límite oficial de 15)
     */
    public record OpenFoodFacts(String url, String contacto, int tiempoMaximoMs, int limitePorMinuto) {}
}
