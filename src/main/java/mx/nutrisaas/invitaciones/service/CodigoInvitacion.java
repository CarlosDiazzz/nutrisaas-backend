package mx.nutrisaas.invitaciones.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/** Código de invitación de 8 caracteres sin caracteres ambiguos (sin 0, O, 1, I ni L), que se muestra como XXXX-XXXX. */
public final class CodigoInvitacion {

    private static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LONGITUD = 8;
    private static final int LONGITUD_GRUPO = 4;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private CodigoInvitacion() {}

    /** Código nuevo sin guion, en mayúsculas. */
    public static String generar() {
        StringBuilder codigo = new StringBuilder(LONGITUD);
        for (int i = 0; i < LONGITUD; i++) {
            codigo.append(ALFABETO.charAt(ALEATORIO.nextInt(ALFABETO.length())));
        }
        return codigo.toString();
    }

    /** Forma que ve el paciente: {@code K7QM-4XTP}. */
    public static String formatear(String codigo) {
        return codigo.substring(0, LONGITUD_GRUPO) + "-" + codigo.substring(LONGITUD_GRUPO);
    }

    /** Lo que escribió el paciente, sin guiones ni espacios y en mayúsculas. */
    public static String normalizar(String escrito) {
        return escrito.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    /** SHA-256 en hexadecimal del código normalizado: lo único que se guarda en la base. */
    public static String hash(String codigoNormalizado) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(codigoNormalizado.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no está disponible en esta JVM", ex);
        }
    }
}
