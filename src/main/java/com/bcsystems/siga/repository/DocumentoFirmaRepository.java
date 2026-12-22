package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.DocumentoFirma;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface DocumentoFirmaRepository extends JpaRepository<DocumentoFirma, Integer> { Optional<DocumentoFirma> findByDocumentoIdDocumentoAndPersonaIdPersona(Integer documentoId, Integer personaId); }
