package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.HoraExtra;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface HoraExtraRepository extends JpaRepository<HoraExtra, Integer> {
    List<HoraExtra> findAllByOrderByFechaDescCreadoEnDesc();
    List<HoraExtra> findByPersonaIdPersonaOrderByFechaDesc(Integer personaId);
    Optional<HoraExtra> findByAsistenciaIdAsistencia(Integer asistenciaId);
}
