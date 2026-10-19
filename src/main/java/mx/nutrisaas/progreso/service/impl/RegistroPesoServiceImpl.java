package mx.nutrisaas.progreso.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.progreso.domain.RegistroProgreso;
import mx.nutrisaas.progreso.dto.RegistroRequest;
import mx.nutrisaas.progreso.dto.RegistroResponse;
import mx.nutrisaas.progreso.repository.RegistroProgresoRepository;
import mx.nutrisaas.progreso.service.RegistroPesoService;
import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.SolicitudInvalidaException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistroPesoServiceImpl implements RegistroPesoService {

    static final int DIAS_HACIA_ATRAS = 90;
    static final String MENSAJE_FECHA_FUTURA = "No puedes registrar una fecha futura.";
    static final String MENSAJE_FECHA_ANTIGUA = "Solo puedes registrar los últimos 90 días.";
    private static final int DECIMALES_PESO = 2;
    private static final int DECIMALES_CINTURA = 1;

    private final RegistroProgresoRepository registros;
    private final CuentaPacienteService cuentas;
    private final ConsultorioService consultorios;

    public RegistroPesoServiceImpl(
            RegistroProgresoRepository registros, CuentaPacienteService cuentas, ConsultorioService consultorios) {
        this.registros = registros;
        this.cuentas = cuentas;
        this.consultorios = consultorios;
    }

    @Override
    @Transactional
    public RegistroResponse guardar(LocalDate fecha, RegistroRequest solicitud) {
        Long consultorioId = TenantContext.consultorioIdActual();
        Long pacienteId = pacienteActivo(consultorioId);
        validarFecha(fecha);
        registros.guardar(
                consultorioId,
                pacienteId,
                fecha,
                solicitud.pesoKg().setScale(DECIMALES_PESO, RoundingMode.HALF_UP),
                redondear(solicitud.cinturaCm()),
                limpiar(solicitud.notas()));
        RegistroProgreso guardado = registros
                .findByPacienteIdAndConsultorioIdAndFecha(pacienteId, consultorioId, fecha)
                .orElseThrow();
        return new RegistroResponse(guardado.getFecha(), guardado.getPesoKg(), guardado.getCinturaCm(), guardado.getNotas());
    }

    @Override
    @Transactional
    public void borrar(LocalDate fecha) {
        Long consultorioId = TenantContext.consultorioIdActual();
        Long pacienteId = pacienteActivo(consultorioId);
        if (registros.borrar(pacienteId, consultorioId, fecha) == 0) {
            throw new RecursoNoEncontradoException("No hay un registro de peso en esa fecha.");
        }
    }

    private Long pacienteActivo(Long consultorioId) {
        var paciente = cuentas.obtener(consultorioId, TenantContext.pacienteIdActual());
        if (!paciente.estaActivo()) {
            throw new AccesoDenegadoException("El paciente está dado de baja.");
        }
        return paciente.getId();
    }

    /** La ventana se mide con el «hoy» del consultorio: 90 días hacia atrás incluidos, nada hacia adelante. */
    private void validarFecha(LocalDate fecha) {
        LocalDate hoy = consultorios.hoy();
        if (fecha.isAfter(hoy)) {
            throw new SolicitudInvalidaException(MENSAJE_FECHA_FUTURA);
        }
        if (fecha.isBefore(hoy.minusDays(DIAS_HACIA_ATRAS))) {
            throw new SolicitudInvalidaException(MENSAJE_FECHA_ANTIGUA);
        }
    }

    private static BigDecimal redondear(BigDecimal cintura) {
        return cintura == null ? null : cintura.setScale(DECIMALES_CINTURA, RoundingMode.HALF_UP);
    }

    private static String limpiar(String notas) {
        return notas == null || notas.isBlank() ? null : notas.trim();
    }
}
