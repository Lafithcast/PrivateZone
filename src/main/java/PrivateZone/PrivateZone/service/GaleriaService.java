package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Categoria;
import PrivateZone.PrivateZone.domain.GaleriaImagen;
import PrivateZone.PrivateZone.dto.GaleriaForm;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;

public interface GaleriaService {

    // imágenes activas por orden y luego las más recientes; con categoriaId solo las de esa categoría
    List<GaleriaImagen> getActivas(Long categoriaId);

    // categorías del Salón para el filtro
    List<Categoria> getCategoriasSalon();

    // portal: todas las imágenes, activas o no
    List<GaleriaImagen> getTodas();

    Optional<GaleriaImagen> buscar(Long id);

    // crea (id nulo, imagen obligatoria) o edita una imagen (imagen opcional que reemplaza a la anterior); lanza ContenidoException si no es válida
    GaleriaImagen guardar(Long id, GaleriaForm form, MultipartFile imagen, Authentication autenticacion);

    GaleriaImagen cambiarActiva(Long id, boolean activa, Authentication autenticacion);

    // borra la imagen de la galería y su archivo
    void eliminar(Long id, Authentication autenticacion);

    // true si el usuario puede gestionar la galería (ADMIN, SUPERVISOR o RECEPCIONISTA)
    boolean puedeGestionar(Authentication autenticacion);
}
