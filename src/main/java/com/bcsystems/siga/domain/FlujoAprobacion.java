package com.bcsystems.siga.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;
import java.util.ArrayList;
import java.util.List;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "flujo_aprobacion")
public class FlujoAprobacion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idFlujo;
    @Column(nullable = false, unique = true, length = 80) private String codigo;
    @Column(nullable = false, length = 140) private String nombre;
    @Column(nullable = false, length = 60) private String tipoSolicitud;
    @Column(length = 255) private String descripcion;
    @Column(nullable = false) @Builder.Default private Boolean activo = true;
    @OneToMany(mappedBy = "flujo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC") @Builder.Default private List<FlujoPaso> pasos = new ArrayList<>();
}
