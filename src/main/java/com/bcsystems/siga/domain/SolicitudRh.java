package com.bcsystems.siga.domain;

import com.bcsystems.siga.domain.en.EstadoSolicitudRh;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.envers.Audited;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "solicitud_rh")
public class SolicitudRh {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idSolicitud;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "id_solicitante") private Persona solicitante;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "id_flujo") private FlujoAprobacion flujo;
    @Column(nullable = false, length = 60) private String tipo;
    @Column(nullable = false, length = 180) private String titulo;
    @Column(length = 2000) private String descripcion;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private Integer minutos;
    @Column(precision = 12, scale = 2) private BigDecimal montoEstimado;
    @Lob private String datosJson;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) @Builder.Default private EstadoSolicitudRh estado = EstadoSolicitudRh.PENDIENTE_APROBACION;
    @CreationTimestamp @Column(nullable = false, updatable = false) private LocalDateTime creadoEn;
    private LocalDateTime actualizadoEn;
    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC, idAprobacion ASC") @Builder.Default private List<SolicitudAprobacion> aprobaciones = new ArrayList<>();
}
