package mx.nutrisaas.paciente.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Consentimiento expreso para el tratamiento de datos sensibles de salud (LFPDPPP). */
@Entity
@Table(name = "consentimientos_privacidad")
public class ConsentimientoPrivacidad {

    private static final String MEDIO_DIGITAL = "DIGITAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private Long pacienteId;

    @Column(name = "version_aviso", nullable = false, length = 20)
    private String versionAviso;

    @Column(nullable = false, length = 10)
    private String medio;

    protected ConsentimientoPrivacidad() {}

    public static ConsentimientoPrivacidad digital(Long consultorioId, Long pacienteId, String versionAviso) {
        ConsentimientoPrivacidad consentimiento = new ConsentimientoPrivacidad();
        consentimiento.consultorioId = consultorioId;
        consentimiento.pacienteId = pacienteId;
        consentimiento.versionAviso = versionAviso;
        consentimiento.medio = MEDIO_DIGITAL;
        return consentimiento;
    }
}
