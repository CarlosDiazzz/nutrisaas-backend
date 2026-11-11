package mx.nutrisaas.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Valores que producción debe definir por variable de entorno, sin valor por defecto. Si falta alguno, la aplicación no
 * arranca y el mensaje dice cuál. Solo se carga con el perfil {@code prod} (ver {@link ProduccionConfig}).
 */
@Validated
@ConfigurationProperties(prefix = "nutrisaas.produccion")
public record ProduccionProperties(
        @NotBlank(message = "Falta la variable DB_URL") String dbUrl,
        @NotBlank(message = "Falta la variable DB_USER") String dbUser,
        @NotBlank(message = "Falta la variable DB_PASSWORD") String dbPassword,
        @NotBlank(message = "Falta la variable JWT_SECRET")
                @Size(min = 32, message = "JWT_SECRET debe tener al menos 32 caracteres")
                String jwtSecret,
        @NotBlank(message = "Falta la variable CORS_ORIGINS")
                @Pattern(regexp = "https://[^,\\s]+(,https://[^,\\s]+)*", message = "CORS_ORIGINS solo admite orígenes https")
                String corsOrigenes,
        @NotBlank(message = "Falta la variable SMTP_HOST") String smtpHost,
        @NotBlank(message = "Falta la variable SMTP_USER") String smtpUser,
        @NotBlank(message = "Falta la variable SMTP_PASSWORD") String smtpPassword,
        @NotBlank(message = "Falta la variable MAIL_REMITENTE") String mailRemitente,
        @NotBlank(message = "Falta la variable WEB_URL")
                @Pattern(regexp = "https://\\S+", message = "WEB_URL debe ser una dirección https")
                String webUrl) {}
