package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.CompendioDocumento;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface CompendioDocumentoRepository extends JpaRepository<CompendioDocumento, Integer> {
    List<CompendioDocumento> findByVigenteTrueAndPublicadoTrueOrderByCategoriaAscTituloAsc();
    List<CompendioDocumento> findByVigenteTrueOrderByCategoriaAscTituloAsc();
}
