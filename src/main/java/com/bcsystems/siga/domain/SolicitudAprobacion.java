package com.bcsystems.siga.domain;

import com.bcsystems.siga.domain.en.EstadoAprobacionRh;
import com.bcsystems.siga.domain.en.ModoAprobacion;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;
import java.time.LocalDateTime;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "solicitud_aprobacion")
public class SolicitudAprobacion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idAprobacion;
    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "id_solicitud") private SolicitudRh solicitud;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "id_aprobador") private Persona aprobador;
    @Column(nullable = false) private Integer orden;
    @Column(nullable = false, length = 120) private String nombrePaso;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private ModoAprobacion modo;
    @Column(nullable = false) @Builder.Default private Integer aprobacionesRequeridas = 1;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) @Builder.Default private EstadoAprobacionRh estado = EstadoAprobacionRh.BLOQUEADA;
    @Column(length = 1000) private String comentario;
    private LocalDateTime respondidoEn;
}
