package mx.nutrisaas.agenda.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import mx.nutrisaas.agenda.repository.CitaPorRecordar;
import mx.nutrisaas.agenda.repository.RecordatorioRepository;
import mx.nutrisaas.agenda.service.PlantillaRecordatorio;
import mx.nutrisaas.agenda.service.RecordatorioService;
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
    private final Clock reloj;
    private final Duration anticipacion;
    private final int tamanoDelLote;

    public RecordatorioServiceImpl(
            RecordatorioRepository repositorio,
            PlantillaRecordatorio plantilla,
            EnviadorCorreo enviador,
            Clock reloj,
            @Value("${nutrisaas.recordatorios.horas-de-anticipacion}") long horasDeAnticipacion,
            @Value("${nutrisaas.recordatorios.tamano-del-lote}") int tamanoDelLote) {
        this.repositorio = repositorio;
        this.plantilla = plantilla;
        this.enviador = enviador;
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
                enviador.enviar(plantilla.armar(cita, ahora));
                repositorio.marcarEnviado(cita.id(), ahora);
                enviados++;
            } catch (CorreoNoEnviadoException ex) {
                // Se reintenta en la siguiente ejecución: la cita sigue sin marca de envío. Solo se registra el id.
                log.warn("No se pudo enviar el recordatorio de la cita {}", cita.id(), ex);
            }
        }
        return enviados;
    }
}
