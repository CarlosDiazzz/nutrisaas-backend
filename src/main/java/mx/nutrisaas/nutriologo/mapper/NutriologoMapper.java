package mx.nutrisaas.nutriologo.mapper;

import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.dto.NutriologoResponse;
import mx.nutrisaas.nutriologo.dto.NutriologoResumenResponse;
import org.springframework.stereotype.Component;

@Component
public class NutriologoMapper {

    public NutriologoResponse aResponse(Nutriologo nutriologo) {
        return new NutriologoResponse(
                nutriologo.getUsuarioId(),
                nutriologo.getNombre(),
                nutriologo.getPrimerApellido(),
                nutriologo.getSegundoApellido(),
                nutriologo.getUsuario().getEmail(),
                nutriologo.getCedulaProfesional(),
                nutriologo.getEspecialidad(),
                nutriologo.isEsResponsable());
    }

    public NutriologoResumenResponse aResumen(Nutriologo nutriologo) {
        return new NutriologoResumenResponse(nutriologo.getUsuarioId(), nutriologo.nombreCompleto());
    }
}
