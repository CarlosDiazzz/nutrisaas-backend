package mx.nutrisaas.catalogo.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import mx.nutrisaas.catalogo.domain.Alimento;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.catalogo.dto.AlimentoRequest;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.dto.UnidadResponse;
import mx.nutrisaas.catalogo.repository.AlimentoRepository;
import mx.nutrisaas.catalogo.service.AlimentoConsultorioService;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlimentoConsultorioServiceImpl implements AlimentoConsultorioService {

    private static final Logger log = LoggerFactory.getLogger(AlimentoConsultorioServiceImpl.class);
    private static final String RECURSO = "ALIMENTO";
    private static final String UNIDAD_GRAMO = "gramo";
    private static final int ESCALA_PESO = 1;
    private static final int ESCALA_CANTIDAD = 2;

    private final AlimentoRepository alimentos;
    private final CatalogoReferencias referencias;
    private final CatalogoService catalogo;
    private final BitacoraService bitacora;
    private final Clock reloj;

    public AlimentoConsultorioServiceImpl(
            AlimentoRepository alimentos,
            CatalogoReferencias referencias,
            CatalogoService catalogo,
            BitacoraService bitacora,
            Clock reloj) {
        this.alimentos = alimentos;
        this.referencias = referencias;
        this.catalogo = catalogo;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    @Override
    @Transactional
    public AlimentoResponse crear(AlimentoRequest solicitud) {
        FuenteAlimento fuente = validarOrigen(solicitud);
        Long consultorioId = TenantContext.consultorioIdActual();
        Alimento alimento = alimentoParaGuardar(consultorioId, fuente, solicitud);
        aplicar(alimento, solicitud);

        alimentos.saveAndFlush(alimento);
        bitacora.registrarAlConfirmar(
                AccionBitacora.IMPORTAR_ALIMENTO,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                consultorioId,
                RECURSO,
                alimento.getId());
        log.info("Alimento {} ({}) agregado al consultorio {}", alimento.getId(), fuente, consultorioId);
        return catalogo.obtenerAlimento(alimento.getId());
    }

    @Override
    @Transactional
    public AlimentoResponse actualizar(Long id, AlimentoRequest solicitud) {
        Alimento alimento = delConsultorio(id);
        aplicar(alimento, solicitud);
        alimentos.saveAndFlush(alimento);
        return catalogo.obtenerAlimento(id);
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        Alimento alimento = delConsultorio(id);
        if (alimentos.estaEnAlgunMenu(id)) {
            alimento.desactivar();
            alimentos.saveAndFlush(alimento);
            return;
        }
        alimentos.delete(alimento);
    }

    private FuenteAlimento validarOrigen(AlimentoRequest solicitud) {
        FuenteAlimento fuente = solicitud.fuente();
        if (fuente == null || fuente == FuenteAlimento.SMAE) {
            throw new ReglaDeNegocioException("El origen debe ser USDA_FDC, OPEN_FOOD_FACTS o PROPIO.");
        }
        boolean traeId = solicitud.fuenteId() != null && !solicitud.fuenteId().isBlank();
        if (fuente.esImportado() && !traeId) {
            throw new ReglaDeNegocioException("Un alimento importado necesita su identificador en la fuente.");
        }
        if (!fuente.esImportado() && traeId) {
            throw new ReglaDeNegocioException("Un alimento propio no lleva identificador externo.");
        }
        return fuente;
    }

    /** Alimento nuevo, o el ya importado pero desactivado (se reactiva en lugar de chocar con la unicidad). */
    private Alimento alimentoParaGuardar(Long consultorioId, FuenteAlimento fuente, AlimentoRequest solicitud) {
        if (!fuente.esImportado()) {
            return Alimento.delConsultorio(consultorioId, fuente, null, null);
        }
        String fuenteId = solicitud.fuenteId().trim();
        Optional<Alimento> existente = alimentos.findByConsultorioIdAndFuenteAndFuenteId(consultorioId, fuente, fuenteId);
        if (existente.isEmpty()) {
            return Alimento.delConsultorio(consultorioId, fuente, fuenteId, Instant.now(reloj));
        }
        if (existente.get().isActivo()) {
            throw new ConflictoException("Ya importaste este alimento.");
        }
        existente.get().reactivar();
        return existente.get();
    }

    private Alimento delConsultorio(Long id) {
        Alimento alimento = alimentos
                .buscarAccesible(id, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Alimento no encontrado."));
        if (alimento.esGlobal()) {
            throw new ReglaDeNegocioException("Los alimentos del SMAE no se pueden modificar.");
        }
        return alimento;
    }

    private void aplicar(Alimento alimento, AlimentoRequest solicitud) {
        if (!referencias.subgruposPorId().containsKey(solicitud.subgrupoId())) {
            throw new ReglaDeNegocioException("El subgrupo elegido no existe.");
        }
        boolean traeCantidad = solicitud.medidaCantidad() != null;
        boolean traeUnidad = solicitud.medidaUnidadId() != null;
        if (traeCantidad != traeUnidad) {
            throw new ReglaDeNegocioException("La medida casera necesita cantidad y unidad.");
        }
        BigDecimal gramos = solicitud.gramosEquivalente();
        // Sin medida casera, el equivalente se expresa en gramos.
        BigDecimal cantidad = traeCantidad ? solicitud.medidaCantidad() : gramos;
        Short unidadId = traeUnidad ? unidadExistente(solicitud.medidaUnidadId()) : unidadGramo();
        alimento.actualizar(
                solicitud.nombre().trim(),
                solicitud.subgrupoId(),
                cantidad.setScale(ESCALA_CANTIDAD, RoundingMode.HALF_UP),
                unidadId,
                gramos.setScale(ESCALA_PESO, RoundingMode.HALF_UP),
                solicitud.energiaKcal100g(),
                solicitud.proteinaG100g(),
                solicitud.lipidosG100g(),
                solicitud.hidratosG100g());
    }

    private Short unidadExistente(Short unidadId) {
        if (!referencias.unidadesPorId().containsKey(unidadId)) {
            throw new ReglaDeNegocioException("La unidad de medida no existe.");
        }
        return unidadId;
    }

    private Short unidadGramo() {
        return referencias.unidadesPorId().values().stream()
                .filter(unidad -> UNIDAD_GRAMO.equals(unidad.nombre()))
                .map(UnidadResponse::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Falta la unidad 'gramo' en el catálogo"));
    }
}
