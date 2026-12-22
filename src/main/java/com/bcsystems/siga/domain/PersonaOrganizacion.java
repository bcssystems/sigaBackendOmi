package com.bcsystems.siga.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;
import java.time.LocalDate;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "persona_organizacion", uniqueConstraints = @UniqueConstraint(columnNames = "id_persona"))
public class PersonaOrganizacion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idPersonaOrganizacion;
    @OneToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "id_persona") private Persona persona;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "id_area") private AreaOrganizacional area;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "id_puesto") private Puesto puesto;
    private LocalDate fechaIngreso;
    @Column(nullable = false) @Builder.Default private Boolean activo = true;
}
