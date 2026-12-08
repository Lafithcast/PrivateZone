package PrivateZone.PrivateZone.repository;

import PrivateZone.PrivateZone.domain.Resena;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ResenaRepository extends JpaRepository<Resena, Long> {

    // reseñas de un servicio con el estado dado, las más recientes primero (vista pública)
    @EntityGraph(attributePaths = "servicio")
    List<Resena> findByServicioIdAndEstadoOrderByCreadaEnDescIdDesc(Long servicioId, String estado);

    // moderación: reseñas con el estado dado, con servicio y moderador cargados
    @EntityGraph(attributePaths = {"servicio", "moderadaPor"})
    List<Resena> findByEstadoOrderByCreadaEnDescIdDesc(String estado);

    // moderación: todas las reseñas
    @EntityGraph(attributePaths = {"servicio", "moderadaPor"})
    List<Resena> findAllByOrderByCreadaEnDescIdDesc();

    long countByEstado(String estado);

    // promedio y cantidad de aprobadas de todos los servicios en una sola consulta (listado del Salón)
    @Query("select r.servicio.id as servicioId, avg(r.calificacion) as promedio, count(r) as cantidad "
            + "from Resena r where r.estado = 'APROBADA' group by r.servicio.id")
    List<ResenaPromedio> resumenAprobadas();
}
