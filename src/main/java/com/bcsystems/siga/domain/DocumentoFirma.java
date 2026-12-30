package com.bcsystems.siga.domain;

import com.bcsystems.siga.domain.en.EstadoFirmaDocumento;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;
import java.time.LocalDateTime;

@Audited
@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "documento_firma", uniqueConstraints = @UniqueConstraint(columnNames = {"id_documento", "id_persona"}))
public class DocumentoFirma {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Integer idFirma;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "id_documento") private CompendioDocumento documento;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "id_persona") private Persona persona;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private EstadoFirmaDocumento estado;
    @Column(length = 128) private String otpHash;
    private LocalDateTime otpExpira;
    @Column(nullable = false) @Builder.Default private Integer intentos = 0;
    private LocalDateTime solicitadoEn;
    private LocalDateTime firmadoEn;
    @Column(length = 64) private String hashDocumento;
    @Column(length = 500) private String firmaImagenRuta;
    @Column(length = 500) private String documentoFirmadoRuta;
    @Column(length = 64) private String hashDocumentoFirmado;
    @Column(length = 80) private String ip;
    @Column(length = 500) private String userAgent;
}
