package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Promocion;
import PrivateZone.PrivateZone.dto.PromocionForm;
import PrivateZone.PrivateZone.dto.PromocionesPortal;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;

public interface PromocionPortalService {

    // todas las promociones con su estado calculado, los conteos y el filtro (VIGENTE, PROGRAMADA, VENCIDA, INACTIVA o TODAS; otro valor equivale a TODAS)
    PromocionesPortal getPromociones(String filtro);

    Optional<Promocion> buscar(Long id);

    // íconos de Bootstrap Icons que se pueden elegir
    List<String> getIconos();

    // crea (id nulo) o edita una promoción; imagen opcional que reemplaza a la anterior; lanza ContenidoException si no es válida
    Promocion guardar(Long id, PromocionForm form, MultipartFile imagen, Authentication autenticacion);

    Promocion cambiarActiva(Long id, boolean activa, Authentication autenticacion);

    // borra la promoción y su imagen
    void eliminar(Long id, Authentication autenticacion);

    // true si el usuario puede gestionar promociones (ADMIN, SUPERVISOR o RECEPCIONISTA)
    boolean puedeGestionar(Authentication autenticacion);
}
