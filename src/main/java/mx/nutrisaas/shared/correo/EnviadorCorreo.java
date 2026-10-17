package mx.nutrisaas.shared.correo;

/** Envía correos. Los servicios dependen de esta interfaz, no de SMTP. */
public interface EnviadorCorreo {

    /**
     * @throws CorreoNoEnviadoException si el correo no pudo enviarse
     */
    void enviar(MensajeCorreo mensaje);
}
