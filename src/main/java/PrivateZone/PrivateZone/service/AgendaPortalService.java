package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.dto.AgendaDia;
import java.time.LocalDate;
import org.springframework.security.core.Authentication;

public interface AgendaPortalService {

    // agenda del Salón de una fecha (hoy si es null) con filtros opcionales y conteos por estado; un ESTILISTA solo ve sus citas
    AgendaDia getAgenda(LocalDate fecha, String estado, Long especialistaId, Authentication autenticacion);

    // cambia el estado de una cita si la transición es válida y la cita es visible para el usuario; si no, lanza AgendaPortalException
    Cita cambiarEstado(Long citaId, String nuevoEstado, Authentication autenticacion);
}
