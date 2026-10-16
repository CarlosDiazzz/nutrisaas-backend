package mx.nutrisaas.config;

import java.util.List;
import mx.nutrisaas.calculos.dominio.CatalogoFormulasGeb;
import mx.nutrisaas.calculos.dominio.FormulaGeb;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Conecta el dominio puro con Spring sin ensuciarlo con anotaciones: toda clase que implemente
 * {@link FormulaGeb} se registra sola, así que agregar una fórmula es agregar una clase.
 */
@Configuration
@ComponentScan(
        basePackageClasses = FormulaGeb.class,
        useDefaultFilters = false,
        includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = FormulaGeb.class))
public class CalculosConfig {

    @Bean
    CatalogoFormulasGeb catalogoFormulasGeb(List<FormulaGeb> formulas) {
        // Orden estable por código: la lista de beans de Spring no garantiza ninguno.
        return new CatalogoFormulasGeb(formulas.stream().sorted(java.util.Comparator.comparing(FormulaGeb::codigo)).toList());
    }
}
