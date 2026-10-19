package mx.nutrisaas.agenda.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import mx.nutrisaas.agenda.repository.CitaPorRecordar;
import mx.nutrisaas.agenda.repository.RecordatorioRepository;
import mx.nutrisaas.agenda.service.PlantillaRecordatorio;
import mx.nutrisaas.agenda.service.RecordatorioService;
import mx.nutrisaas.agenda.service.TextoPushCita;
import mx.nutrisaas.notificaciones.domain.TipoNotificacion;
import mx.nutrisaas.notificaciones.service.NotificacionService;
import mx.nutrisaas.shared.correo.CorreoNoEnviadoException;
import mx.nutrisaas.shared.correo.EnviadorCorreo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecordatorioServiceImpl implements RecordatorioService {

    private static final Logger log = LoggerFactory.getLogger(RecordatorioServiceImpl.class);

    private final RecordatorioRepository repositorio;
    private final PlantillaRecordatorio plantilla;
    private final EnviadorCorreo enviador;
    private final NotificacionService notificaciones;
    private final TextoPushCita textoPush;
    private final Clock reloj;
    private final Duration anticipacion;
    private final int tamanoDelLote;

    public RecordatorioServiceImpl(
            RecordatorioRepository repositorio,
            PlantillaRecordatorio plantilla,
            EnviadorCorreo enviador,
            NotificacionService notificaciones,
            TextoPushCita textoPush,
            Clock reloj,
            @Value("${nutrisaas.recordatorios.horas-de-anticipacion}") long horasDeAnticipacion,
            @Value("${nutrisaas.recordatorios.tamano-del-lote}") int tamanoDelLote) {
        this.repositorio = repositorio;
        this.plantilla = plantilla;
        this.enviador = enviador;
        this.notificaciones = notificaciones;
        this.textoPush = textoPush;
        this.reloj = reloj;
        this.anticipacion = Duration.ofHours(horasDeAnticipacion);
        this.tamanoDelLote = tamanoDelLote;
    }

    @Override
    @Transactional
    public int enviarPendientes() {
        Instant ahora = reloj.instant();
        List<CitaPorRecordar> pendientes =
                repositorio.bloquearPendientes(ahora, ahora.plus(anticipacion), tamanoDelLote);
        int enviados = 0;
        for (CitaPorRecordar cita : pendientes) {
            try {
                if (cita.emailContacto() != null) {
                    enviador.enviar(plantilla.armar(cita, ahora));
                }
                notificarPorPush(cita, ahora);
                repositorio.marcarEnviado(cita.id(), ahora);
                enviados++;
            } catch (CorreoNoEnviadoException ex) {
                // Se reintenta en la siguiente ejecución: la cita sigue sin marca de envío. Solo se registra el id.
                log.warn("No se pudo enviar el recordatorio de la cita {}", cita.id(), ex);
            }
        }
        return enviados;
    }

    /**
     * Si el paciente tiene cuenta móvil, el recordatorio también es una notificación, en la misma transacción que
     * la marca de envío: no se duplica si el correo se reintenta, y el push sale solo después del commit.
     */
    private void notificarPorPush(CitaPorRecordar cita, Instant ahora) {
        if (cita.pacienteUsuarioId() == null) {
            return;
        }
        TextoPushCita.Texto texto = textoPush.armar(cita, ahora);
        notificaciones.notificar(cita.pacienteUsuarioId(), TipoNotificacion.CITA, texto.titulo(), texto.mensaje(), cita.id());
    }
}
