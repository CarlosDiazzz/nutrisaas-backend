package mx.nutrisaas.shared.correo;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/** Envío por SMTP (Mailpit en desarrollo; el servidor real se configura con las variables SMTP_*). */
@Service
public class EnviadorCorreoSmtp implements EnviadorCorreo {

    private static final String CODIFICACION = "UTF-8";

    private final JavaMailSender enviador;
    private final String direccionRemitente;

    public EnviadorCorreoSmtp(JavaMailSender enviador, @Value("${nutrisaas.correo.remitente}") String direccionRemitente) {
        this.enviador = enviador;
        this.direccionRemitente = direccionRemitente;
    }

    @Override
    public void enviar(MensajeCorreo mensaje) {
        try {
            MimeMessage correo = enviador.createMimeMessage();
            MimeMessageHelper ayudante = new MimeMessageHelper(correo, CODIFICACION);
            ayudante.setFrom(direccionRemitente, mensaje.nombreRemitente());
            ayudante.setTo(mensaje.para());
            ayudante.setSubject(mensaje.asunto());
            ayudante.setText(mensaje.cuerpoHtml(), true);
            enviador.send(correo);
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            throw new CorreoNoEnviadoException("No se pudo enviar el correo", ex);
        }
    }
}
