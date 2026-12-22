package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.SolicitudAprobacion;
import com.bcsystems.siga.domain.en.EstadoAprobacionRh;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface SolicitudAprobacionRepository extends JpaRepository<SolicitudAprobacion, Integer> {
    List<SolicitudAprobacion> findBySolicitudIdSolicitudAndOrdenOrderByIdAprobacionAsc(Integer solicitudId, Integer orden);
    Optional<SolicitudAprobacion> findBySolicitudIdSolicitudAndAprobadorIdPersona(Integer solicitudId, Integer personaId);
    List<SolicitudAprobacion> findByAprobadorIdPersonaAndEstadoOrderBySolicitudCreadoEnDesc(Integer personaId, EstadoAprobacionRh estado);
}
