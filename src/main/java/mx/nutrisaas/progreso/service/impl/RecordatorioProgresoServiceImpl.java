package mx.nutrisaas.progreso.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import mx.nutrisaas.notificaciones.domain.TipoNotificacion;
import mx.nutrisaas.notificaciones.service.NotificacionService;
import mx.nutrisaas.progreso.repository.PacientesSinRegistroRepository;
import mx.nutrisaas.progreso.repository.PacientesSinRegistroRepository.Destinatario;
import mx.nutrisaas.progreso.service.RecordatorioProgresoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecordatorioProgresoServiceImpl implements RecordatorioProgresoService {

    static final String TITULO = "¿Ya te pesaste esta semana?";
    static final String MENSAJE = "Registra tu peso para que tu nutrióloga vea tu avance.";

    private final PacientesSinRegistroRepository repositorio;
    private final NotificacionService notificaciones;
    private final Clock reloj;
    private final int dia;
    private final int hora;
    private final int diasSinRegistro;

    public RecordatorioProgresoServiceImpl(
            PacientesSinRegistroRepository repositorio,
            NotificacionService notificaciones,
            Clock reloj,
            @Value("${nutrisaas.progreso-semanal.dia-de-la-semana}") int dia,
            @Value("${nutrisaas.progreso-semanal.hora}") int hora,
            @Value("${nutrisaas.progreso-semanal.dias-sin-registro}") int diasSinRegistro) {
        this.repositorio = repositorio;
        this.notificaciones = notificaciones;
        this.reloj = reloj;
        this.dia = dia;
        this.hora = hora;
        this.diasSinRegistro = diasSinRegistro;
    }

    // Una sola transacción: los bloqueos de los pacientes duran hasta el commit, y los push salen después de él.
    @Override
    @Transactional
    public int enviarPendientes() {
        Instant ahora = reloj.instant();
        List<Destinatario> pendientes = repositorio.bloquearPendientes(ahora, dia, hora, diasSinRegistro);
        int avisados = 0;
        for (Destinatario destinatario : pendientes) {
            // Con el paciente ya bloqueado se confirma que otra ejecución no lo avisó mientras tanto.
            if (!repositorio.yaAvisado(destinatario.usuarioId(), ahora)) {
                notificaciones.notificar(destinatario.usuarioId(), TipoNotificacion.PROGRESO, TITULO, MENSAJE, null);
                avisados++;
            }
        }
        return avisados;
    }
}
