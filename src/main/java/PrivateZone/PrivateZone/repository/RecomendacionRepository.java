package PrivateZone.PrivateZone.repository;

import PrivateZone.PrivateZone.domain.Recomendacion;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RecomendacionRepository extends JpaRepository<Recomendacion, Long> {

    @EntityGraph(attributePaths = "producto")
    List<Recomendacion> findByColaboradorIdIn(List<Long> colaboradorIds);
}
