package mx.nutrisaas.catalogo.mapper;

import mx.nutrisaas.catalogo.domain.Alimento;
import mx.nutrisaas.catalogo.domain.SubgrupoAlimento;
import mx.nutrisaas.catalogo.domain.TiempoComida;
import mx.nutrisaas.catalogo.domain.UnidadMedida;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.dto.UnidadResponse;
import org.springframework.stereotype.Component;

@Component
public class CatalogoMapper {

    public SubgrupoResponse aResponse(SubgrupoAlimento subgrupo) {
        return new SubgrupoResponse(
                subgrupo.getId(),
                subgrupo.getGrupoId(),
                subgrupo.getNombre(),
                subgrupo.getEnergiaKcal(),
                subgrupo.getProteinaG(),
                subgrupo.getLipidosG(),
                subgrupo.getHidratosG());
    }

    public UnidadResponse aResponse(UnidadMedida unidad) {
        return new UnidadResponse(unidad.getId(), unidad.getNombre(), unidad.getAbreviatura());
    }

    public TiempoComidaResponse aResponse(TiempoComida tiempo) {
        return new TiempoComidaResponse(tiempo.getCodigo(), tiempo.getNombre(), tiempo.getOrden());
    }

    public AlimentoResponse aResponse(
            Alimento alimento, SubgrupoResponse subgrupo, UnidadResponse unidad, String grupoNombre) {
        return new AlimentoResponse(
                alimento.getId(),
                alimento.getNombre(),
                alimento.getCantidad(),
                unidad,
                alimento.getPesoBrutoG(),
                alimento.getPesoNetoG(),
                subgrupo,
                grupoNombre,
                alimento.getFuente(),
                alimento.getFuenteId(),
                !alimento.esGlobal(),
                alimento.isActivo(),
                alimento.getEnergiaKcal100g(),
                alimento.getProteinaG100g(),
                alimento.getLipidosG100g(),
                alimento.getHidratosG100g());
    }
}
