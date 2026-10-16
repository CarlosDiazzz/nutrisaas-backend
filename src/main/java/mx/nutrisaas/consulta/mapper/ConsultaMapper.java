package mx.nutrisaas.consulta.mapper;

import mx.nutrisaas.consulta.domain.Consulta;
import mx.nutrisaas.calculos.dominio.Imc;
import mx.nutrisaas.consulta.domain.Medicion;
import mx.nutrisaas.consulta.dto.ConsultaResponse;
import mx.nutrisaas.consulta.dto.MedicionResponse;
import org.springframework.stereotype.Component;

@Component
public class ConsultaMapper {

    public ConsultaResponse aResponse(Consulta consulta) {
        return new ConsultaResponse(
                consulta.getId(),
                consulta.getFecha(),
                consulta.getNutriologoId(),
                consulta.getCitaId(),
                consulta.getMotivo(),
                consulta.getNotas(),
                aResponse(consulta.getMedicion()));
    }

    private MedicionResponse aResponse(Medicion medicion) {
        Imc imc = medicion.imc();
        return new MedicionResponse(
                medicion.getPesoKg(),
                medicion.getTallaCm(),
                medicion.getCinturaCm(),
                medicion.getCaderaCm(),
                medicion.getPorcentajeGrasa(),
                imc.valor(),
                new MedicionResponse.Clasificacion(imc.clasificacion(), imc.clasificacion().etiqueta()));
    }
}
