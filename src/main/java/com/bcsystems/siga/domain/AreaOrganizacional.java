package com.bcsystems.siga.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "area_organizacional")
public class AreaOrganizacional {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idArea;
    @Column(nullable = false, length = 120) private String nombre;
    @Column(length = 30, unique = true) private String codigo;
    @Column(length = 255) private String descripcion;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "id_area_padre") private AreaOrganizacional areaPadre;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "id_responsable") private Persona responsable;
    @Column(nullable = false) @Builder.Default private Boolean activo = true;
}
