package mx.nutrisaas.planes.mapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Texto de una porción: cantidad × equivalentes con su unidad, con fracciones legibles. 2 eq de una pieza →
 * "2 piezas"; un tercio de taza → "⅓ taza"; 30 g × 2 → "60 g".
 */
public final class FormatoPorcion {

    private static final double TOLERANCIA_FRACCION = 0.02;
    private static final List<Fraccion> FRACCIONES = List.of(
            new Fraccion(1.0 / 4, "¼"),
            new Fraccion(1.0 / 3, "⅓"),
            new Fraccion(1.0 / 2, "½"),
            new Fraccion(2.0 / 3, "⅔"),
            new Fraccion(3.0 / 4, "¾"));
    private static final Map<String, String> ABREVIADAS = Map.of("gramo", "g", "mililitro", "ml");
    private static final int DECIMALES = 2;

    private record Fraccion(double valor, String texto) {}

    private FormatoPorcion() {}

    public static String formatear(BigDecimal cantidadPorEquivalente, BigDecimal equivalentes, String unidad) {
        BigDecimal total = cantidadPorEquivalente.multiply(equivalentes);
        String texto = cantidad(total.doubleValue());
        String abreviada = ABREVIADAS.get(unidad);
        if (abreviada != null) {
            return texto + " " + abreviada;
        }
        // Las unidades terminan en vocal: el plural solo agrega una "s" cuando es más de una.
        return texto + " " + (total.doubleValue() > 1 + TOLERANCIA_FRACCION ? unidad + "s" : unidad);
    }

    /** 0.5 → "½", 0.33 → "⅓", 1.5 → "1 ½", 2 → "2". */
    static String cantidad(double numero) {
        int entero = (int) Math.floor(numero + TOLERANCIA_FRACCION);
        double resto = numero - entero;
        if (entero > 0 && Math.abs(resto) <= TOLERANCIA_FRACCION) {
            return String.valueOf(entero); // 0.99 de taza es 1 taza
        }
        for (Fraccion fraccion : FRACCIONES) {
            if (Math.abs(fraccion.valor() - resto) <= TOLERANCIA_FRACCION) {
                return entero > 0 ? entero + " " + fraccion.texto() : fraccion.texto();
            }
        }
        return BigDecimal.valueOf(numero).setScale(DECIMALES, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
