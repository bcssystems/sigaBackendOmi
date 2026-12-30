package com.bcsystems.siga.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "puesto")
public class Puesto {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idPuesto;
    @Column(nullable = false, unique = true, length = 120) private String nombre;
    @Column(length = 255) private String descripcion;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "id_area") private AreaOrganizacional area;
    @Column(nullable = false) @Builder.Default private Boolean activo = true;
}
