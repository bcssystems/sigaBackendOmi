package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.FlujoAprobacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface FlujoAprobacionRepository extends JpaRepository<FlujoAprobacion, Integer> {
    List<FlujoAprobacion> findByActivoTrueOrderByNombreAsc();
    Optional<FlujoAprobacion> findByCodigoIgnoreCase(String codigo);
    Optional<FlujoAprobacion> findFirstByTipoSolicitudIgnoreCaseAndActivoTrueOrderByIdFlujoDesc(String tipoSolicitud);
}
