package mx.nutrisaas.nutriologo.service.impl;

import java.util.List;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.dto.NutriologoRequest;
import mx.nutrisaas.nutriologo.dto.NutriologoResponse;
import mx.nutrisaas.nutriologo.dto.NutriologoResumenResponse;
import mx.nutrisaas.nutriologo.mapper.NutriologoMapper;
import mx.nutrisaas.nutriologo.repository.NutriologoRepository;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.usuario.domain.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NutriologoServiceImpl implements NutriologoService {

    private final NutriologoRepository repositorio;
    private final NutriologoMapper mapper;

    public NutriologoServiceImpl(NutriologoRepository repositorio, NutriologoMapper mapper) {
        this.repositorio = repositorio;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public Nutriologo crearResponsable(
            Usuario usuario, Long consultorioId, String nombre, String primerApellido, String segundoApellido) {
        return repositorio.save(new Nutriologo(
                usuario, consultorioId, nombre.trim(), primerApellido.trim(), limpiar(segundoApellido), true));
    }

    @Override
    @Transactional(readOnly = true)
    public Nutriologo obtenerPorUsuarioId(Long usuarioId) {
        return repositorio
                .findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Nutriólogo no encontrado."));
    }

    @Override
    @Transactional(readOnly = true)
    public Nutriologo obtenerResponsable(Long consultorioId) {
        return repositorio
                .findFirstByConsultorioIdAndEsResponsableTrue(consultorioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Nutriólogo no encontrado."));
    }

    @Override
    @Transactional(readOnly = true)
    public Nutriologo obtenerDelConsultorio(Long usuarioId) {
        return repositorio
                .findByUsuarioIdAndConsultorioId(usuarioId, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Nutriólogo no encontrado."));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NutriologoResumenResponse> listarDelConsultorio() {
        return repositorio
                .findByConsultorioIdOrderByPrimerApellidoAscNombreAsc(TenantContext.consultorioIdActual())
                .stream()
                .map(mapper::aResumen)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public NutriologoResponse obtenerYo() {
        return mapper.aResponse(obtenerActual());
    }

    @Override
    @Transactional
    public NutriologoResponse actualizarYo(NutriologoRequest solicitud) {
        Nutriologo nutriologo = obtenerActual();
        nutriologo.actualizarPerfil(
                solicitud.nombre().trim(),
                solicitud.primerApellido().trim(),
                limpiar(solicitud.segundoApellido()),
                limpiar(solicitud.cedulaProfesional()),
                limpiar(solicitud.especialidad()));
        return mapper.aResponse(nutriologo);
    }

    private Nutriologo obtenerActual() {
        return repositorio
                .findByUsuarioIdAndConsultorioId(TenantContext.usuarioIdActual(), TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Nutriólogo no encontrado."));
    }

    // Los campos opcionales vacíos se guardan como nulos (la cédula tiene UNIQUE y CHECK).
    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> usuarioIdsDelConsultorio(Long consultorioId) {
        return repositorio.findByConsultorioIdOrderByPrimerApellidoAscNombreAsc(consultorioId).stream()
                .map(Nutriologo::getUsuarioId)
                .toList();
    }
}
