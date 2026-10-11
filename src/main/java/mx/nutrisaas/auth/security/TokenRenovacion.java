package mx.nutrisaas.auth.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Generación y hash del token de renovación opaco. */
public final class TokenRenovacion {

    private static final int BYTES_ALEATORIOS = 32;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private TokenRenovacion() {}

    /** Token aleatorio de 32 bytes, en Base64 URL sin relleno. */
    public static String generar() {
        byte[] bytes = new byte[BYTES_ALEATORIOS];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 en hexadecimal (64 caracteres), la forma en que se guarda en la base. */
    public static String hash(String token) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no está disponible en esta JVM", ex);
        }
    }
}
