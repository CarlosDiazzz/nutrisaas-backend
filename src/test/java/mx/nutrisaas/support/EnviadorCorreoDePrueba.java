package mx.nutrisaas.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import mx.nutrisaas.shared.correo.CorreoNoEnviadoException;
import mx.nutrisaas.shared.correo.EnviadorCorreo;
import mx.nutrisaas.shared.correo.MensajeCorreo;

/** Reemplaza al envío SMTP en las pruebas: guarda los correos y permite simular lentitud o fallas. */
public class EnviadorCorreoDePrueba implements EnviadorCorreo {

    private final List<MensajeCorreo> enviados = new CopyOnWriteArrayList<>();
    private volatile long retrasoMs;
    private volatile boolean fallar;

    @Override
    public void enviar(MensajeCorreo mensaje) {
        if (retrasoMs > 0) {
            try {
                Thread.sleep(retrasoMs);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        if (fallar) {
            throw new CorreoNoEnviadoException("Falla simulada del servidor de correo", new IllegalStateException());
        }
        enviados.add(mensaje);
    }

    /** Correos enviados a una dirección (el contenedor de pruebas es compartido, así que se filtra por destinatario). */
    public List<MensajeCorreo> enviadosA(String direccion) {
        return enviados.stream().filter(m -> m.para().equals(direccion)).toList();
    }

    public void simularRetraso(long milisegundos) {
        this.retrasoMs = milisegundos;
    }

    public void simularFalla(boolean fallar) {
        this.fallar = fallar;
    }

    public void restablecer() {
        retrasoMs = 0;
        fallar = false;
    }
}
