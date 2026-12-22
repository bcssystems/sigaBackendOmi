package com.bcsystems.siga.repository;
import com.bcsystems.siga.domain.Puesto;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PuestoRepository extends JpaRepository<Puesto, Integer> {
    List<Puesto> findByActivoTrueOrderByNombreAsc();
    List<Puesto> findAllByOrderByNombreAsc();
    boolean existsByNombreIgnoreCase(String nombre);
}
