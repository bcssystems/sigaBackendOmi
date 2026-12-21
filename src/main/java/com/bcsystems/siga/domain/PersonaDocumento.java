package com.bcsystems.siga.domain;

import com.bcsystems.siga.domain.en.TipoDocumentoPersona;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;

import java.time.LocalDateTime;

@Audited
@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "persona_documento", uniqueConstraints = @UniqueConstraint(name = "uk_persona_documento_tipo", columnNames = {"id_persona", "tipo"}))
public class PersonaDocumento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idPersonaDocumento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_persona", nullable = false)
    private Persona persona;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private TipoDocumentoPersona tipo;

    @Column(nullable = false, length = 500)
    private String rutaPrivada;

    @Column(nullable = false, length = 255)
    private String nombreArchivo;

    @Column(nullable = false, length = 120)
    private String tipoContenido;

    @Column(nullable = false)
    private Long tamano;

    @Column(nullable = false)
    private LocalDateTime fechaActualizacion;

    @Column(length = 180)
    private String actualizadoPor;
}
