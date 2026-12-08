package PrivateZone.PrivateZone.repository;

import PrivateZone.PrivateZone.domain.GaleriaImagen;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GaleriaImagenRepository extends JpaRepository<GaleriaImagen, Long> {

    // galería pública: imágenes activas por orden y luego las más recientes primero
    @EntityGraph(attributePaths = "categoria")
    List<GaleriaImagen> findByActivaTrueOrderByOrdenAscCreadaEnDescIdDesc();

    @EntityGraph(attributePaths = "categoria")
    List<GaleriaImagen> findByActivaTrueAndCategoriaIdOrderByOrdenAscCreadaEnDescIdDesc(Long categoriaId);

    // portal: todas las imágenes con su categoría cargada
    @EntityGraph(attributePaths = "categoria")
    List<GaleriaImagen> findAllByOrderByOrdenAscCreadaEnDescIdDesc();
}
