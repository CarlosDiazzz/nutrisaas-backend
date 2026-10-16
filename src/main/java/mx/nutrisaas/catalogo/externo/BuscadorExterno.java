package mx.nutrisaas.catalogo.externo;

import java.util.List;
import java.util.Optional;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

/**
 * Consulta las fuentes con caché de 24 horas (Caffeine). La llave es la fuente más la consulta normalizada, así
 * que dos nutriólogos que buscan lo mismo no gastan dos peticiones del límite. Es un componente aparte porque
 * {@code @Cacheable} no funciona al llamar a un método de la misma clase. No guarda nada por consultorio.
 */
@Component
public class BuscadorExterno {

    private final List<FuenteAlimentosExterna> fuentes;

    public BuscadorExterno(List<FuenteAlimentosExterna> fuentes) {
        this.fuentes = fuentes;
    }

    /** La fuente solicitada, aunque no esté configurada (quien llama decide qué hacer). */
    public FuenteAlimentosExterna fuente(FuenteAlimento fuente) {
        return fuentes.stream()
                .filter(candidata -> candidata.fuente() == fuente)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No hay adaptador para la fuente " + fuente));
    }

    public List<FuenteAlimentosExterna> todas() {
        return fuentes;
    }

    @Cacheable(cacheNames = "externo-busquedas", key = "#fuente.name() + ':' + #textoNormalizado + ':' + #pagina")
    public PaginaExterna buscar(FuenteAlimento fuente, String textoNormalizado, int pagina) {
        return fuente(fuente).buscar(textoNormalizado, pagina);
    }

    /** Un producto por su identificador. Si no existe no se guarda en caché (puede aparecer después). */
    @Cacheable(cacheNames = "externo-productos", key = "#fuente.name() + ':' + #idExterno", unless = "#result == null")
    public AlimentoExterno obtener(FuenteAlimento fuente, String idExterno) {
        Optional<AlimentoExterno> alimento = fuente(fuente).obtener(idExterno);
        return alimento.orElse(null);
    }

    /** Falla con 503 si la fuente no tiene su llave o contacto. */
    public FuenteAlimentosExterna fuenteConfigurada(FuenteAlimento fuente) {
        FuenteAlimentosExterna adaptador = fuente(fuente);
        if (!adaptador.estaConfigurada()) {
            throw new ServicioExternoNoDisponibleException("La fuente " + fuente + " no está configurada en este entorno.");
        }
        return adaptador;
    }
}
