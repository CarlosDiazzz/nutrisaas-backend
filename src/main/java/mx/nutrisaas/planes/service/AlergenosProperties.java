package mx.nutrisaas.planes.service;

import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Diccionario orientativo de alérgenos ({@code nutrisaas.alergenos}): sustancia → palabras que aparecen en el
 * nombre del alimento o de su subgrupo. Las llaves van sin acentos y en minúsculas.
 */
@ConfigurationProperties(prefix = "nutrisaas")
public record AlergenosProperties(Map<String, List<String>> alergenos) {

    public AlergenosProperties {
        alergenos = alergenos == null ? Map.of() : alergenos;
    }
}
