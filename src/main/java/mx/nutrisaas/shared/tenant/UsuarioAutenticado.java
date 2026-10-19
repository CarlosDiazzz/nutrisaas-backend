package mx.nutrisaas.shared.tenant;

/**
 * Usuario de la petición actual, reconstruido desde los claims del JWT.
 *
 * @param id identificador del usuario ({@code sub})
 * @param rol rol de la cuenta (ADMIN, NUTRIOLOGO o PACIENTE)
 * @param consultorioId consultorio al que pertenece; es la única fuente del tenant
 * @param nombre nombre de pila, para mostrarlo en la interfaz
 * @param pacienteId paciente de la cuenta; solo tiene valor cuando el rol es PACIENTE
 */
public record UsuarioAutenticado(Long id, String rol, Long consultorioId, String nombre, Long pacienteId) {

    public UsuarioAutenticado(Long id, String rol, Long consultorioId, String nombre) {
        this(id, rol, consultorioId, nombre, null);
    }
}
