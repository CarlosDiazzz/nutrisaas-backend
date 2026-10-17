package mx.nutrisaas.planes.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import mx.nutrisaas.paciente.domain.TipoAlergia;
import org.springframework.stereotype.Component;

/**
 * Relaciona las alergias e intolerancias registradas con los alimentos. Es orientativo: los alimentos no tienen
 * alérgenos capturados, así que se compara sin acentos ni mayúsculas la sustancia (y las palabras de su entrada en
 * el diccionario) con el nombre del alimento y de su subgrupo.
 */
@Component
public class ReglasAlergenos {

    private static final java.util.regex.Pattern MARCAS_DE_ACENTO =
            java.util.regex.Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    /** Una alergia o intolerancia registrada del paciente. */
    public record Sustancia(String nombre, TipoAlergia tipo) {}

    /** Aviso de que un alimento podría contener la sustancia. */
    public record Aviso(String sustancia, TipoAlergia tipo) {}

    private final Map<String, List<String>> diccionario;

    public ReglasAlergenos(AlergenosProperties propiedades) {
        this.diccionario = Map.copyOf(propiedades.alergenos());
    }

    public List<Aviso> avisos(List<Sustancia> sustancias, String nombreAlimento, String nombreSubgrupo) {
        String texto = normalizar(nombreAlimento + " " + nombreSubgrupo);
        List<Aviso> avisos = new ArrayList<>();
        for (Sustancia sustancia : sustancias) {
            if (coincide(sustancia.nombre(), texto)) {
                avisos.add(new Aviso(sustancia.nombre(), sustancia.tipo()));
            }
        }
        return avisos;
    }

    private boolean coincide(String sustancia, String texto) {
        String clave = normalizar(sustancia);
        if (clave.isBlank()) {
            return false;
        }
        if (texto.contains(clave)) {
            return true;
        }
        return diccionario.getOrDefault(clave, List.of()).stream()
                .map(ReglasAlergenos::normalizar)
                .anyMatch(texto::contains);
    }

    static String normalizar(String texto) {
        String descompuesto = Normalizer.normalize(texto, Normalizer.Form.NFD);
        return MARCAS_DE_ACENTO.matcher(descompuesto).replaceAll("").toLowerCase(Locale.ROOT).trim();
    }
}
