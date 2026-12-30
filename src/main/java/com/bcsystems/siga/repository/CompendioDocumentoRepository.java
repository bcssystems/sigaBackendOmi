package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.CompendioDocumento;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import com.bcsystems.siga.domain.en.TipoDocumentoPersona;
public interface CompendioDocumentoRepository extends JpaRepository<CompendioDocumento, Integer> {
    List<CompendioDocumento> findByVigenteTrueAndPublicadoTrueOrderByCategoriaAscTituloAsc();
    List<CompendioDocumento> findByVigenteTrueOrderByCategoriaAscTituloAsc();
    List<CompendioDocumento> findByGrupoVersionOrderByVersionAsc(String grupoVersion);
    Optional<CompendioDocumento> findFirstByTipoDocumentoRelacionadoAndVigenteTrueAndPublicadoTrue(TipoDocumentoPersona tipo);
}
