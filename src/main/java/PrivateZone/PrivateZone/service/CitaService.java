package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Servicio;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface CitaService {

    Cita guardar(Cita cita);

    Optional<Cita> buscarPorId(Long id);

    // true si otra cita del especialista, no cancelada, se traslapa con [hora, hora + duración)
    boolean especialistaOcupado(Long especialistaId, LocalDate fecha, LocalTime hora, int duracionMinutos);

    // primera especialista ACTIVA del servicio (orden por id) libre en ese horario; vacío si todas están ocupadas o no hay
    Optional<Colaborador> buscarEspecialistaLibre(Servicio servicio, LocalDate fecha, LocalTime hora);

    // true si el servicio tiene al menos una especialista ACTIVA asociada
    boolean tieneEspecialistasActivas(Servicio servicio);

    // true si hay disponibilidad: la especialista elegida está libre o, sin preferencia, hay alguna libre (si el servicio no tiene especialistas, siempre true)
    boolean hayDisponibilidad(Servicio servicio, Long especialistaId, LocalDate fecha, LocalTime hora);

    // true si la fecha es hoy y la hora ya pasó
    boolean esHoraPasada(LocalDate fecha, LocalTime hora);

    // revisa hora pasada y disponibilidad, asigna especialista si no hay preferencia y guarda, todo en una transacción; lanza AgendaException si no se puede
    Cita agendar(Cita cita);

    void confirmarPago(Cita cita, String idCaptura);

    // horas de inicio válidas para el servicio: cada 30 minutos y terminando antes del cierre
    List<LocalTime> getHorasInicio(Servicio servicio);

    // true si la fecha cae en un día de atención
    boolean esDiaLaboral(LocalDate fecha);

    // horas de inicio libres de un día con las mismas reglas del agendado (sin preferencia de especialista); vacío si el día no es laboral o ya pasó
    List<LocalTime> getHorasLibres(Servicio servicio, LocalDate fecha);

    // hora de apertura y de cierre de la atención
    LocalTime getHoraApertura();

    LocalTime getHoraCierre();
}
