package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Resena;
import PrivateZone.PrivateZone.dto.ResenaForm;
import PrivateZone.PrivateZone.dto.ResenaResumen;
import PrivateZone.PrivateZone.dto.ResenasModeracion;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.core.Authentication;

public interface ResenaService {

    // guarda una reseña PENDIENTE; vacío si el campo señuelo venía lleno (no se guarda nada); lanza ResenaException si no es válida
    Optional<Resena> crear(Long servicioId, ResenaForm form);

    // reseñas aprobadas de un servicio, las más recientes primero
    List<Resena> getAprobadas(Long servicioId);

    // promedio y cantidad de aprobadas por id de servicio, en una sola consulta; los servicios sin reseñas no aparecen
    Map<Long, ResenaResumen> getResumenPorServicio();

    // reseñas para moderar con el filtro dado (PENDIENTE, APROBADA, RECHAZADA o TODAS; otro valor equivale a PENDIENTE) y los conteos
    ResenasModeracion getModeracion(String filtro);

    // aprueba o rechaza una reseña y registra quién y cuándo; lanza ResenaException si el id no existe o la transición no es válida
    Resena cambiarEstado(Long id, String nuevoEstado, Authentication autenticacion);

    // true si el usuario tiene un rol que puede moderar reseñas (ADMIN, SUPERVISOR o RECEPCIONISTA)
    boolean puedeModerar(Authentication autenticacion);
}
