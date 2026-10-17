package mx.nutrisaas.inicio.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import mx.nutrisaas.agenda.domain.EstadoCita;
import mx.nutrisaas.agenda.dto.CitaResponse;
import mx.nutrisaas.agenda.service.AgendaService;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.inicio.dto.InicioResumenResponse;
import mx.nutrisaas.inicio.service.InicioService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InicioServiceImpl implements InicioService {

    private final AgendaService agenda;
    private final PacienteService pacientes;
    private final ConsultaService consultas;
    private final ConsultorioService consultorios;
    private final Clock reloj;

    public InicioServiceImpl(
            AgendaService agenda,
            PacienteService pacientes,
            ConsultaService consultas,
            ConsultorioService consultorios,
            Clock reloj) {
        this.agenda = agenda;
        this.pacientes = pacientes;
        this.consultas = consultas;
        this.consultorios = consultorios;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public InicioResumenResponse obtenerResumen() {
        // Los límites del día y del mes se calculan en la zona del consultorio, no en UTC.
        ZoneId zona = consultorios.zonaHorariaActual();
        LocalDate hoy = LocalDate.now(reloj.withZone(zona));
        Instant inicioDelDia = hoy.atStartOfDay(zona).toInstant();
        Instant finDelDia = hoy.plusDays(1).atStartOfDay(zona).toInstant();
        LocalDate primerDiaDelMes = hoy.withDayOfMonth(1);
        Instant inicioDelMes = primerDiaDelMes.atStartOfDay(zona).toInstant();
        Instant inicioDelMesSiguiente = primerDiaDelMes.plusMonths(1).atStartOfDay(zona).toInstant();

        List<CitaResponse> citasDeHoy = agenda.listar(inicioDelDia, finDelDia, null, null);
        long vigentes = citasDeHoy.stream().filter(cita -> cita.estado() != EstadoCita.CANCELADA).count();
        return new InicioResumenResponse(
                TenantContext.usuarioActual().nombre(),
                hoy,
                vigentes,
                pacientes.contarActivos(),
                consultas.contar(inicioDelMes, inicioDelMesSiguiente),
                agenda.contarRecordatoriosEnviados(inicioDelDia, finDelDia),
                citasDeHoy);
    }
}
