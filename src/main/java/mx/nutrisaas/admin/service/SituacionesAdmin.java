package mx.nutrisaas.admin.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mx.nutrisaas.admin.repository.EstadisticasAdminRepository;
import mx.nutrisaas.admin.repository.EstadisticasAdminRepository.FilaConsultorio;
import mx.nutrisaas.consultorio.domain.EstadoConsultorio;
import mx.nutrisaas.suscripciones.domain.CalculadoraSituacion;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.domain.Suscripcion;
import mx.nutrisaas.suscripciones.service.GestionSuscripcionService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los consultorios con su situación calculada. El panel y los listados filtran por situación, que no se guarda:
 * se calcula con los periodos y la fecha de hoy en la zona de cada consultorio, igual que para el nutriólogo.
 */
@Component
public class SituacionesAdmin {

    /** Un consultorio con su responsable, sus conteos y su situación. */
    public record Fila(FilaConsultorio datos, EstadoSuscripcion estado) {}

    private final EstadisticasAdminRepository estadisticas;
    private final GestionSuscripcionService suscripciones;
    private final Clock reloj;

    public SituacionesAdmin(EstadisticasAdminRepository estadisticas, GestionSuscripcionService suscripciones, Clock reloj) {
        this.estadisticas = estadisticas;
        this.suscripciones = suscripciones;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<Fila> todos() {
        List<FilaConsultorio> filas = estadisticas.consultorios();
        Map<Long, List<Suscripcion>> periodos = suscripciones.periodosDe(filas.stream().map(FilaConsultorio::id).toList());
        return filas.stream().map(fila -> new Fila(fila, calcular(fila, periodos.getOrDefault(fila.id(), List.of())))).toList();
    }

    @Transactional(readOnly = true)
    public Optional<Fila> uno(Long consultorioId) {
        return estadisticas.consultorio(consultorioId).map(fila -> {
            List<Suscripcion> periodos = suscripciones.periodosDe(List.of(consultorioId)).getOrDefault(consultorioId, List.of());
            return new Fila(fila, calcular(fila, periodos));
        });
    }

    private EstadoSuscripcion calcular(FilaConsultorio fila, List<Suscripcion> periodos) {
        LocalDate hoy = LocalDate.now(reloj.withZone(ZoneId.of(fila.zonaHoraria())));
        return CalculadoraSituacion.calcular(fila.id(), EstadoConsultorio.valueOf(fila.estado()), periodos, hoy);
    }
}
