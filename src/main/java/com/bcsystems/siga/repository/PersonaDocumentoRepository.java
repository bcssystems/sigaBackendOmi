package com.bcsystems.siga.repository;

import com.bcsystems.siga.domain.PersonaDocumento;
import com.bcsystems.siga.domain.en.TipoDocumentoPersona;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PersonaDocumentoRepository extends JpaRepository<PersonaDocumento, Integer> {
    List<PersonaDocumento> findByPersonaIdPersonaOrderByTipoAsc(Integer personaId);
    Optional<PersonaDocumento> findByPersonaIdPersonaAndTipo(Integer personaId, TipoDocumentoPersona tipo);
}
