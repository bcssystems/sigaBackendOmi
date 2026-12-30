package com.bcsystems.siga.domain;

import com.bcsystems.siga.domain.en.EstadoHoraExtra;
import com.bcsystems.siga.domain.en.TipoCompensacionHoraExtra;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "hora_extra")
public class HoraExtra {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idHoraExtra;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "id_persona") private Persona persona;
    @Column(nullable = false) private LocalDate fecha;
    @Column(nullable = false) private Integer minutos;
    @Column(length = 1000) private String motivo;
    @Enumerated(EnumType.STRING) @Column(length = 12) private TipoCompensacionHoraExtra compensacion;
    @Column(precision = 12, scale = 2) private BigDecimal monto;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 14) @Builder.Default private EstadoHoraExtra estado = EstadoHoraExtra.PENDIENTE;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "id_aprobador") private Persona aprobador;
    private LocalDate fechaCompensacion;
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @OneToOne(fetch = FetchType.EAGER) @JoinColumn(name = "id_asistencia", unique = true) private Asistencia asistencia;
    @Column(nullable = false) @Builder.Default private Integer minutosUtilizados = 0;
    @CreationTimestamp @Column(nullable = false, updatable = false) private LocalDateTime creadoEn;
}
