package mx.nutrisaas.calculos.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import mx.nutrisaas.calculos.dominio.CalculadoraEdad;
import mx.nutrisaas.calculos.dominio.CalculadoraEnergia;
import mx.nutrisaas.calculos.dominio.CalculadoraImc;
import mx.nutrisaas.calculos.dominio.CalculoInvalidoException;
import mx.nutrisaas.calculos.dominio.CatalogoFormulasGeb;
import mx.nutrisaas.calculos.dominio.DistribucionMacros;
import mx.nutrisaas.calculos.dominio.FormulaGeb;
import mx.nutrisaas.calculos.dominio.Imc;
import mx.nutrisaas.calculos.dominio.Macronutriente;
import mx.nutrisaas.calculos.dominio.Sexo;
import mx.nutrisaas.calculos.dto.RequerimientoRequest;
import mx.nutrisaas.calculos.dto.RequerimientoResponse;
import mx.nutrisaas.calculos.dto.RequerimientoResponse.Aviso;
import mx.nutrisaas.calculos.dto.RequerimientoResponse.GebPorFormula;
import mx.nutrisaas.calculos.dto.RequerimientoResponse.ImcResponse;
import mx.nutrisaas.calculos.dto.RequerimientoResponse.Macro;
import mx.nutrisaas.calculos.dto.RequerimientoResponse.MacrosResponse;
import mx.nutrisaas.calculos.service.CalculoRequerimientoService;
import mx.nutrisaas.consulta.dto.MedicionParaCalculo;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.service.ExpedienteService;
import mx.nutrisaas.paciente.service.PacienteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CalculoRequerimientoServiceImpl implements CalculoRequerimientoService {

    private static final String FORMULA_POR_DEFECTO = "MIFFLIN_ST_JEOR";
    private static final int DECIMALES = 1;

    private final PacienteService pacientes;
    private final ConsultaService consultas;
    private final ExpedienteService expedientes;
    private final CatalogoFormulasGeb formulas;
    private final Clock reloj;

    public CalculoRequerimientoServiceImpl(
            PacienteService pacientes,
            ConsultaService consultas,
            ExpedienteService expedientes,
            CatalogoFormulasGeb formulas,
            Clock reloj) {
        this.pacientes = pacientes;
        this.consultas = consultas;
        this.expedientes = expedientes;
        this.formulas = formulas;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public RequerimientoResponse calcular(RequerimientoRequest solicitud) {
        // Primero lo que puede dar 404/422: paciente y consulta siempre del consultorio del JWT.
        Paciente paciente = pacientes.obtenerDelConsultorio(solicitud.pacienteId());
        MedicionParaCalculo medicion = consultas.medicionParaCalculo(paciente.getId(), solicitud.consultaId());
        NivelActividadResponse nivel = expedientes.nivelActividad(paciente.getId()).orElse(null);

        FormulaGeb elegida = formulas.porCodigo(solicitud.formulaGeb() == null ? FORMULA_POR_DEFECTO : solicitud.formulaGeb());
        BigDecimal factor = solicitud.factorActividad() != null
                ? solicitud.factorActividad()
                : nivel != null ? nivel.factorSugerido() : null;
        if (factor == null) {
            throw new CalculoInvalidoException("Indica el factor de actividad: el paciente no tiene nivel de actividad en su expediente.");
        }

        int edad = CalculadoraEdad.aniosCumplidos(paciente.getFechaNacimiento(), LocalDate.now(reloj));
        Sexo sexo = Sexo.deCodigo(paciente.getSexo());
        BigDecimal gebElegido = elegida.calcular(sexo, medicion.pesoKg(), medicion.tallaCm(), edad);
        BigDecimal get = CalculadoraEnergia.get(gebElegido, factor);
        List<GebPorFormula> porFormula = formulas.todas().stream()
                .map(f -> new GebPorFormula(
                        f.codigo(), f.nombre(), redondear(f.calcular(sexo, medicion.pesoKg(), medicion.tallaCm(), edad))))
                .toList();
        Imc imc = CalculadoraImc.calcular(medicion.pesoKg(), medicion.tallaCm());

        return new RequerimientoResponse(
                paciente.getId(),
                medicion.consultaId(),
                medicion.fecha(),
                edad,
                medicion.pesoKg(),
                medicion.tallaCm(),
                new ImcResponse(imc.valor(), imc.clasificacion().name(), imc.clasificacion().etiqueta(), imc.clasificacion().variante()),
                nivel == null ? null : nivel.codigo(),
                nivel == null ? null : nivel.descripcion(),
                nivel == null ? null : nivel.factorSugerido(),
                factor,
                porFormula,
                elegida.codigo(),
                redondear(gebElegido),
                redondear(get),
                solicitud.kcalObjetivo(),
                solicitud.kcalObjetivo() == null ? null : redondear(solicitud.kcalObjetivo().subtract(get)),
                macros(solicitud));
    }

    /** Los tres datos juntos o ninguno: con uno o dos no hay con qué repartir. */
    private MacrosResponse macros(RequerimientoRequest solicitud) {
        BigDecimal[] datos = {solicitud.kcalObjetivo(), solicitud.proteinaPct(), solicitud.lipidosPct()};
        long enviados = java.util.Arrays.stream(datos).filter(java.util.Objects::nonNull).count();
        if (enviados == 0) {
            return null;
        }
        if (enviados < datos.length) {
            throw new CalculoInvalidoException("Para calcular macronutrientes envía kcalObjetivo, proteinaPct y lipidosPct.");
        }
        DistribucionMacros distribucion = new DistribucionMacros(datos[0], datos[1], datos[2]);
        List<Aviso> avisos = distribucion.avisos().stream()
                .map(aviso -> new Aviso(aviso.macronutriente().name(), aviso.mensaje()))
                .toList();
        return new MacrosResponse(
                macro(distribucion, Macronutriente.PROTEINA),
                macro(distribucion, Macronutriente.LIPIDOS),
                macro(distribucion, Macronutriente.HIDRATOS),
                avisos);
    }

    private static Macro macro(DistribucionMacros distribucion, Macronutriente macro) {
        return new Macro(
                redondear(distribucion.porcentaje(macro)),
                redondear(distribucion.gramosDe(macro)),
                redondear(distribucion.kcalDe(macro)));
    }

    // Se redondea solo al presentar.
    private static BigDecimal redondear(BigDecimal valor) {
        return valor.setScale(DECIMALES, RoundingMode.HALF_UP);
    }
}
