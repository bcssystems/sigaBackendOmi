package com.bcsystems.siga.repository;

import com.bcsystems.siga.domain.CorreoCuenta;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CorreoCuentaRepository extends JpaRepository<CorreoCuenta, Long> {
    Optional<CorreoCuenta> findByPersonaIdPersona(Integer personaId);
    Optional<CorreoCuenta> findByCorreoIgnoreCase(String correo);
}
