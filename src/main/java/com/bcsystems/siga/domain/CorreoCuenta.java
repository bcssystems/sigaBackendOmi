package com.bcsystems.siga.domain;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Table(name = "correo_cuenta", uniqueConstraints = @UniqueConstraint(name = "uk_correo_cuenta_persona", columnNames = "persona_id"))
public class CorreoCuenta {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idCorreoCuenta;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "persona_id", nullable = false)
    private Persona persona;
    @Column(nullable = false, unique = true, length = 180)
    private String correo;
    @JsonIgnore
    @Column(nullable = false, columnDefinition = "TEXT")
    private String passwordCifrada;
    @Builder.Default @Column(nullable = false)
    private Boolean activa = true;
    private LocalDateTime ultimaConexion;
    @Column(length = 500)
    private String ultimoError;
}
