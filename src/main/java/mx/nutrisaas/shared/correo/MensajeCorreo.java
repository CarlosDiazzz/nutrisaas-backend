package mx.nutrisaas.shared.correo;

/**
 * Correo HTML listo para enviar.
 *
 * @param para dirección del destinatario
 * @param nombreRemitente nombre que ve el destinatario (el consultorio)
 * @param asunto asunto del correo
 * @param cuerpoHtml contenido en HTML
 */
public record MensajeCorreo(String para, String nombreRemitente, String asunto, String cuerpoHtml) {}
