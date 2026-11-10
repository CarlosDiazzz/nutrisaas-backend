package mx.nutrisaas.nutriologo.service;

import java.util.List;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.dto.NutriologoRequest;
import mx.nutrisaas.nutriologo.dto.NutriologoResponse;
import mx.nutrisaas.nutriologo.dto.NutriologoResumenResponse;
import mx.nutrisaas.usuario.domain.Usuario;

public interface NutriologoService {

    /** Crea el nutriólogo responsable de un consultorio recién registrado. */
    Nutriologo crearResponsable(
            Usuario usuario, Long consultorioId, String nombre, String primerApellido, String segundoApellido);

    /** Perfil por id de usuario, para armar la sesión de una cuenta ya identificada. */
    Nutriologo obtenerPorUsuarioId(Long usuarioId);

    /** Ids de usuario de todo el personal de un consultorio (para revocar sus sesiones al suspenderlo). */
    List<Long> usuarioIdsDelConsultorio(Long consultorioId);

    /** Nutriólogo responsable del consultorio; el que atiende al paciente cuando aún no tiene citas. */
    Nutriologo obtenerResponsable(Long consultorioId);

    /** Nutriólogo del consultorio del usuario autenticado; uno de otro consultorio responde 404. */
    Nutriologo obtenerDelConsultorio(Long usuarioId);

    List<NutriologoResumenResponse> listarDelConsultorio();

    NutriologoResponse obtenerYo();

    NutriologoResponse actualizarYo(NutriologoRequest solicitud);
}
