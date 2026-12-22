package com.bcsystems.siga.domain;

import com.bcsystems.siga.domain.en.ModoAprobacion;
import com.bcsystems.siga.domain.en.TipoAprobador;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "flujo_paso")
public class FlujoPaso {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idPaso;
    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "id_flujo") private FlujoAprobacion flujo;
    @Column(nullable = false) private Integer orden;
    @Column(nullable = false, length = 120) private String nombre;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private TipoAprobador tipoAprobador;
    @Column(nullable = false) private Integer referenciaId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) @Builder.Default private ModoAprobacion modo = ModoAprobacion.UNO;
    @Column(nullable = false) @Builder.Default private Integer aprobacionesRequeridas = 1;
}
