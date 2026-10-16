package mx.nutrisaas.calculos.dominio;

/** Sexo biológico que usan las ecuaciones de gasto energético. */
public enum Sexo {
    MUJER,
    HOMBRE;

    /** Convierte el código guardado en el paciente: {@code F} o {@code M}. */
    public static Sexo deCodigo(String codigo) {
        return switch (codigo) {
            case "F" -> MUJER;
            case "M" -> HOMBRE;
            default -> throw new CalculoInvalidoException("Sexo no válido: " + codigo);
        };
    }
}
