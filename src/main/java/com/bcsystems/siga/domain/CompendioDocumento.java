package com.bcsystems.siga.domain;

import com.bcsystems.siga.domain.en.TipoDocumentoPersona;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.envers.Audited;
import java.time.LocalDateTime;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "compendio_documento")
public class CompendioDocumento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Integer idDocumento;
    @Column(nullable = false, length = 180) private String titulo;
    @Column(nullable = false, length = 80) private String categoria;
    @Column(length = 1000) private String descripcion;
    @Column(nullable = false, length = 255) private String nombreArchivo;
    @Column(nullable = false, length = 255) private String nombreGuardado;
    @Column(nullable = false, length = 500) private String rutaPrivada;
    @Column(nullable = false, length = 120) private String tipoContenido;
    @Column(nullable = false) private Long tamano;
    @Column(nullable = false) @Builder.Default private Integer version = 1;
    @Column(nullable = false) @Builder.Default private Boolean vigente = true;
    @Column(nullable = false) @Builder.Default private Boolean publicado = true;
    @Column(nullable = false) @Builder.Default private Boolean requiereLectura = false;
    @Column(nullable = false) @Builder.Default private Boolean requiereFirma = false;
    @Column(nullable = false, length = 180) private String subidoPor;
    @Column(nullable = false, length = 64) private String hashArchivo;
    @Column(length = 36) private String grupoVersion;
    @Enumerated(EnumType.STRING) @Column(length = 50) private TipoDocumentoPersona tipoDocumentoRelacionado;
    @CreationTimestamp @Column(nullable = false, updatable = false) private LocalDateTime fechaPublicacion;
}
