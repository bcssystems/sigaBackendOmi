package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.AreaOrganizacional;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface AreaOrganizacionalRepository extends JpaRepository<AreaOrganizacional, Integer> {
    List<AreaOrganizacional> findByActivoTrueOrderByNombreAsc();
    List<AreaOrganizacional> findAllByOrderByNombreAsc();
    boolean existsByCodigoIgnoreCase(String codigo);
}
