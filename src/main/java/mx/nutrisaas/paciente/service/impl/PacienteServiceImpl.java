package mx.nutrisaas.paciente.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.paciente.domain.ConsentimientoPrivacidad;
import mx.nutrisaas.paciente.domain.Expediente;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.dto.PacienteCreacionRequest;
import mx.nutrisaas.paciente.dto.PacienteEdicionRequest;
import mx.nutrisaas.paciente.dto.PacienteResponse;
import mx.nutrisaas.paciente.dto.PacienteResumenResponse;
import mx.nutrisaas.paciente.mapper.PacienteMapper;
import mx.nutrisaas.paciente.repository.ConsentimientoPrivacidadRepository;
import mx.nutrisaas.paciente.repository.ExpedienteRepository;
import mx.nutrisaas.paciente.repository.PacienteBusqueda;
import mx.nutrisaas.paciente.repository.PacienteRepository;
import mx.nutrisaas.paciente.service.EstadoPaciente;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.suscripciones.service.LimitesPlanService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PacienteServiceImpl implements PacienteService {

    private static final String RECURSO = "PACIENTE";
    // Versión vigente del aviso de privacidad que el paciente aceptó.
    private static final String VERSION_AVISO_PRIVACIDAD = "1.0";

    private final PacienteRepository pacientes;
    private final ExpedienteRepository expedientes;
    private final ConsentimientoPrivacidadRepository consentimientos;
    private final PacienteBusqueda busqueda;
    private final ConsultorioService consultorios;
    private final BitacoraService bitacora;
    private final PacienteMapper mapper;
    private final LimitesPlanService limites;
    private final Clock reloj;

    public PacienteServiceImpl(
            PacienteRepository pacientes,
            ExpedienteRepository expedientes,
            ConsentimientoPrivacidadRepository consentimientos,
            PacienteBusqueda busqueda,
            ConsultorioService consultorios,
            BitacoraService bitacora,
            PacienteMapper mapper,
            LimitesPlanService limites,
            Clock reloj) {
        this.pacientes = pacientes;
        this.expedientes = expedientes;
        this.consentimientos = consentimientos;
        this.busqueda = busqueda;
        this.consultorios = consultorios;
        this.bitacora = bitacora;
        this.mapper = mapper;
        this.limites = limites;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<PacienteResumenResponse> listar(
            String texto, EstadoPaciente estado, int pagina, int tamano) {
        LocalDate hoy = consultorios.hoy();
        var resultado = busqueda.buscar(
                TenantContext.consultorioIdActual(),
                texto == null ? "" : texto,
                estado == EstadoPaciente.BAJA,
                PageRequest.of(pagina, tamano));
        return PaginaResponse.de(resultado, listado -> mapper.aResumen(listado, hoy));
    }

    @Override
    @Transactional
    public PacienteResponse crear(PacienteCreacionRequest solicitud) {
        Long consultorioId = TenantContext.consultorioIdActual();
        // Con el consultorio bloqueado, dos altas simultáneas no se pasan del máximo de pacientes activos del plan.
        limites.verificarAltaDePaciente(consultorioId, () -> pacientes.countByConsultorioIdAndFechaBajaIsNull(consultorioId));
        Paciente paciente = pacientes.save(new Paciente(
                consultorioId,
                solicitud.nombre().trim(),
                solicitud.primerApellido().trim(),
                limpiar(solicitud.segundoApellido()),
                solicitud.fechaNacimiento(),
                solicitud.sexo(),
                limpiar(solicitud.telefono()),
                aMinusculas(solicitud.emailContacto())));
        expedientes.save(new Expediente(paciente));
        consentimientos.save(
                ConsentimientoPrivacidad.digital(consultorioId, paciente.getId(), VERSION_AVISO_PRIVACIDAD));
        registrar(AccionBitacora.CREAR_PACIENTE, paciente.getId());
        return mapper.aResponse(paciente, consultorios.hoy());
    }

    @Override
    @Transactional(readOnly = true)
    public PacienteResponse obtener(Long id) {
        return mapper.aResponse(obtenerDelConsultorio(id), consultorios.hoy());
    }

    @Override
    @Transactional
    public PacienteResponse actualizar(Long id, PacienteEdicionRequest solicitud) {
        Paciente paciente = obtenerDelConsultorio(id);
        paciente.actualizarDatos(
                solicitud.nombre().trim(),
                solicitud.primerApellido().trim(),
                limpiar(solicitud.segundoApellido()),
                solicitud.fechaNacimiento(),
                solicitud.sexo(),
                limpiar(solicitud.telefono()),
                aMinusculas(solicitud.emailContacto()));
        registrar(AccionBitacora.EDITAR_PACIENTE, id);
        return mapper.aResponse(paciente, consultorios.hoy());
    }

    @Override
    @Transactional
    public void darDeBaja(Long id) {
        obtenerDelConsultorio(id).darDeBaja(reloj.instant());
        registrar(AccionBitacora.BAJA_PACIENTE, id);
    }

    @Override
    @Transactional(readOnly = true)
    public Paciente obtenerDelConsultorio(Long id) {
        Long consultorioId = TenantContext.consultorioIdActual();
        return pacientes.findByIdAndConsultorioId(id, consultorioId).orElseThrow(() -> {
            // Se registra aparte (REQUIRES_NEW) para que el intento quede aunque esta transacción se revierta.
            bitacora.registrar(
                    AccionBitacora.ACCESO_DENEGADO,
                    ResultadoBitacora.DENEGADO,
                    TenantContext.usuarioIdActual(),
                    consultorioId,
                    RECURSO,
                    id);
            return new RecursoNoEncontradoException("Paciente no encontrado.");
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> nombresCompletos(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return pacientes.findByIdInAndConsultorioId(ids, TenantContext.consultorioIdActual()).stream()
                .collect(Collectors.toMap(Paciente::getId, Paciente::nombreCompleto));
    }

    @Override
    @Transactional(readOnly = true)
    public long contarActivos() {
        return pacientes.countByConsultorioIdAndFechaBajaIsNull(TenantContext.consultorioIdActual());
    }

    private void registrar(AccionBitacora accion, Long pacienteId) {
        bitacora.registrarAlConfirmar(
                accion,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                TenantContext.consultorioIdActual(),
                RECURSO,
                pacienteId);
    }

    // Los opcionales vacíos se guardan como nulos: la base valida el formato del teléfono y del correo.
    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    // La base exige correos en minúsculas.
    private static String aMinusculas(String correo) {
        String limpio = limpiar(correo);
        return limpio == null ? null : limpio.toLowerCase(java.util.Locale.ROOT);
    }
}
