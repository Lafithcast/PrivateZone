package PrivateZone.PrivateZone.repository;

import PrivateZone.PrivateZone.domain.Pedido;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    // pedidos de un día en orden de retiro, con sus productos cargados
    @EntityGraph(attributePaths = {"detalles", "detalles.producto"})
    List<Pedido> findByFechaOrderByHoraRetiroAscIdAsc(LocalDate fecha);
}
