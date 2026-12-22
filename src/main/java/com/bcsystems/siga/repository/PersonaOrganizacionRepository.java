package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.PersonaOrganizacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface PersonaOrganizacionRepository extends JpaRepository<PersonaOrganizacion, Integer> {
    Optional<PersonaOrganizacion> findByPersonaIdPersona(Integer personaId);
    List<PersonaOrganizacion> findByActivoTrueOrderByPersonaNombreAsc();
}
