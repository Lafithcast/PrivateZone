package PrivateZone.PrivateZone.repository;

import PrivateZone.PrivateZone.domain.Cita;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CitaRepository extends JpaRepository<Cita, Long> {

    // citas de un especialista en una fecha que no tengan el estado dado (se usa para ignorar las CANCELADA)
    @EntityGraph(attributePaths = "servicio")
    List<Cita> findByEspecialistaIdAndFechaAndEstadoNot(Long especialistaId, LocalDate fecha, String estado);

    // todas las citas de una fecha en orden de hora, con servicio y especialista cargados (Resumen del día)
    @EntityGraph(attributePaths = {"servicio", "especialista"})
    List<Cita> findByFechaOrderByHoraAsc(LocalDate fecha);

    // citas de una fecha de un especialista en orden de hora, con servicio y especialista cargados (Agenda de citas)
    @EntityGraph(attributePaths = {"servicio", "especialista"})
    List<Cita> findByFechaAndEspecialistaIdOrderByHoraAsc(LocalDate fecha, Long especialistaId);

    Optional<Cita> findByPaypalOrderId(String paypalOrderId);
}
