package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.SolicitudRh;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface SolicitudRhRepository extends JpaRepository<SolicitudRh, Integer> {
    List<SolicitudRh> findAllByOrderByCreadoEnDesc();
    List<SolicitudRh> findBySolicitanteIdPersonaOrderByCreadoEnDesc(Integer personaId);
}
