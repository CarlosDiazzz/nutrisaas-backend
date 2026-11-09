package mx.nutrisaas.consultorio.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.domain.HorarioAtencion;
import mx.nutrisaas.consultorio.dto.ConsultorioRequest;
import mx.nutrisaas.consultorio.dto.ConsultorioResponse;
import mx.nutrisaas.consultorio.dto.HorarioRequest;
import mx.nutrisaas.consultorio.dto.HorarioResponse;
import mx.nutrisaas.consultorio.mapper.ConsultorioMapper;
import mx.nutrisaas.consultorio.repository.ConsultorioRepository;
import mx.nutrisaas.consultorio.repository.HorarioAtencionRepository;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultorioServiceImpl implements ConsultorioService {

    private final ConsultorioRepository consultorios;
    private final HorarioAtencionRepository horarios;
    private final ConsultorioMapper mapper;
    private final Clock reloj;

    public ConsultorioServiceImpl(
            ConsultorioRepository consultorios,
            HorarioAtencionRepository horarios,
            ConsultorioMapper mapper,
            Clock reloj) {
        this.consultorios = consultorios;
        this.horarios = horarios;
        this.mapper = mapper;
        this.reloj = reloj;
    }

    @Override
    @Transactional
    public Consultorio crear(String nombre) {
        return consultorios.save(new Consultorio(nombre.trim()));
    }

    @Override
    @Transactional(readOnly = true)
    public Consultorio obtener(Long consultorioId) {
        return consultorios
                .findById(consultorioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Consultorio no encontrado."));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Consultorio bloquear(Long consultorioId) {
        return consultorios
                .bloquearPorId(consultorioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Consultorio no encontrado."));
    }

    @Override
    @Transactional
    public void suspender(Long consultorioId) {
        obtener(consultorioId).suspender();
    }

    @Override
    @Transactional
    public void reactivar(Long consultorioId) {
        obtener(consultorioId).reactivar();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Consultorio> listarTodos() {
        return consultorios.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public ConsultorioResponse obtenerActual() {
        return mapper.aResponse(obtener(TenantContext.consultorioIdActual()));
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneId zonaHorariaActual() {
        return ZoneId.of(obtener(TenantContext.consultorioIdActual()).getZonaHoraria());
    }

    @Override
    @Transactional(readOnly = true)
    public LocalDate hoy() {
        return LocalDate.now(reloj.withZone(zonaHorariaActual()));
    }

    @Override
    @Transactional
    public ConsultorioResponse actualizar(ConsultorioRequest solicitud) {
        Consultorio consultorio = obtener(TenantContext.consultorioIdActual());
        consultorio.actualizar(
                solicitud.nombre().trim(), solicitud.telefono(), solicitud.direccion(), solicitud.zonaHoraria());
        return mapper.aResponse(consultorio);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HorarioResponse> listarHorarios() {
        return horarios
                .findByConsultorioIdOrderByDiaSemanaAscHoraInicioAsc(TenantContext.consultorioIdActual())
                .stream()
                .map(mapper::aResponse)
                .toList();
    }

    @Override
    @Transactional
    public List<HorarioResponse> reemplazarHorarios(List<HorarioRequest> bloques) {
        Long consultorioId = TenantContext.consultorioIdActual();
        List<HorarioAtencion> nuevos = bloques.stream()
                .map(bloque -> new HorarioAtencion(
                        consultorioId, bloque.diaSemana(), bloque.horaInicio(), bloque.horaFin()))
                .toList();
        validarBloques(nuevos);

        horarios.eliminarPorConsultorio(consultorioId);
        horarios.saveAll(nuevos);
        return listarHorarios();
    }

    private static void validarBloques(List<HorarioAtencion> bloques) {
        for (HorarioAtencion bloque : bloques) {
            if (!bloque.getHoraFin().isAfter(bloque.getHoraInicio())) {
                throw new ReglaDeNegocioException("La hora de fin debe ser posterior a la hora de inicio.");
            }
        }
        List<HorarioAtencion> revisados = new ArrayList<>();
        for (HorarioAtencion bloque : bloques) {
            if (revisados.stream().anyMatch(bloque::seTraslapaCon)) {
                throw new ConflictoException("Hay bloques de horario que se traslapan el mismo día.");
            }
            revisados.add(bloque);
        }
    }
}
