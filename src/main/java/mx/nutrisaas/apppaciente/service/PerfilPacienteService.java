package mx.nutrisaas.apppaciente.service;

import mx.nutrisaas.apppaciente.dto.YoResponse;

/** Datos del paciente autenticado. El paciente sale solo del JWT, nunca de la petición. */
public interface PerfilPacienteService {

    YoResponse obtenerYo();
}
