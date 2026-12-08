package PrivateZone.PrivateZone.repository;

import PrivateZone.PrivateZone.domain.TokenRecuperacion;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TokenRecuperacionRepository extends JpaRepository<TokenRecuperacion, Long> {

    // el colaborador se carga junto con el token
    @EntityGraph(attributePaths = "colaborador")
    Optional<TokenRecuperacion> findByTokenHash(String tokenHash);

    // al pedir un enlace nuevo, los anteriores sin usar dejan de servir
    @Modifying
    @Query("update TokenRecuperacion t set t.usado = true where t.colaborador.id = :colaboradorId and t.usado = false")
    int marcarUsadosPorColaborador(@Param("colaboradorId") Long colaboradorId);
}
