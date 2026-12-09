package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.repository.CitaRepository;
import PrivateZone.PrivateZone.service.AgendaException;
import PrivateZone.PrivateZone.service.CitaService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CitaServiceImpl implements CitaService {

    // horario tomado de footer.horario1 (lun a sáb, 8:00 a. m. a 5:00 p. m.); actualizar si el negocio confirma otro
    private static final int APERTURA_MINUTOS = 8 * 60;
    private static final int CIERRE_MINUTOS = 17 * 60;
    private static final int INTERVALO_MINUTOS = 30;
    private static final DayOfWeek DIA_NO_LABORAL = DayOfWeek.SUNDAY;
    private static final String ESTADO_CANCELADA = "CANCELADA";
    private static final String ESTADO_CONFIRMADA = "CONFIRMADA";

    private final CitaRepository citaRepository;

    public CitaServiceImpl(CitaRepository citaRepository) {
        this.citaRepository = citaRepository;
    }

    @Override
    @Transactional
    public Cita guardar(Cita cita) {
        return citaRepository.save(cita);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cita> buscarPorId(Long id) {
        return citaRepository.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean especialistaOcupado(Long especialistaId, LocalDate fecha, LocalTime hora, int duracionMinutos) {
        int inicio = hora.toSecondOfDay() / 60;
        int fin = inicio + duracionMinutos;
        // las citas CANCELADAS no bloquean el horario
        for (Cita c : citaRepository.findByEspecialistaIdAndFechaAndEstadoNot(especialistaId, fecha, ESTADO_CANCELADA)) {
            int citaInicio = c.getHora().toSecondOfDay() / 60;
            int citaFin = citaInicio + c.getServicio().getDuracionMinutos();
            if (citaInicio < fin && citaFin > inicio) {
                return true;
            }
        }
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Colaborador> buscarEspecialistaLibre(Servicio servicio, LocalDate fecha, LocalTime hora) {
        for (Colaborador c : especialistasActivas(servicio)) {
            if (!especialistaOcupado(c.getId(), fecha, hora, servicio.getDuracionMinutos())) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean tieneEspecialistasActivas(Servicio servicio) {
        return !especialistasActivas(servicio).isEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hayDisponibilidad(Servicio servicio, Long especialistaId, LocalDate fecha, LocalTime hora) {
        if (especialistaId != null) {
            return !especialistaOcupado(especialistaId, fecha, hora, servicio.getDuracionMinutos());
        }
        // sin especialistas asociadas no se revisa disponibilidad
        if (!tieneEspecialistasActivas(servicio)) {
            return true;
        }
        return buscarEspecialistaLibre(servicio, fecha, hora).isPresent();
    }

    @Override
    public boolean esHoraPasada(LocalDate fecha, LocalTime hora) {
        return fecha.equals(LocalDate.now()) && hora.isBefore(LocalTime.now());
    }

    @Override
    @Transactional
    public Cita agendar(Cita cita) {
        Servicio servicio = cita.getServicio();
        if (esHoraPasada(cita.getFecha(), cita.getHora())) {
            throw new AgendaException("agenda.error.horaPasada");
        }
        if (cita.getEspecialista() != null) {
            if (especialistaOcupado(cita.getEspecialista().getId(), cita.getFecha(), cita.getHora(),
                    servicio.getDuracionMinutos())) {
                throw new AgendaException("agenda.error.ocupado");
            }
        } else if (tieneEspecialistasActivas(servicio)) {
            // sin preferencia: se asigna la primera especialista libre
            Colaborador libre = buscarEspecialistaLibre(servicio, cita.getFecha(), cita.getHora())
                    .orElseThrow(() -> new AgendaException("agenda.error.sinEspecialistaLibre"));
            cita.setEspecialista(libre);
        }
        return citaRepository.save(cita);
    }

    @Override
    @Transactional
    public void confirmarPago(Cita cita, String idCaptura) {
        cita.setEstado(ESTADO_CONFIRMADA);
        cita.setPaypalCaptureId(idCaptura);
        citaRepository.save(cita);
    }

    // especialistas activas del servicio ordenadas por id
    private List<Colaborador> especialistasActivas(Servicio servicio) {
        List<Colaborador> activas = new ArrayList<>();
        for (Colaborador c : servicio.getEspecialistas()) {
            if ("ACTIVO".equals(c.getEstado())) {
                activas.add(c);
            }
        }
        activas.sort(Comparator.comparing(Colaborador::getId));
        return activas;
    }

    @Override
    public List<LocalTime> getHorasInicio(Servicio servicio) {
        List<LocalTime> horas = new ArrayList<>();
        for (int m = APERTURA_MINUTOS; m + servicio.getDuracionMinutos() <= CIERRE_MINUTOS; m += INTERVALO_MINUTOS) {
            horas.add(LocalTime.of(m / 60, m % 60));
        }
        return horas;
    }

    @Override
    public boolean esDiaLaboral(LocalDate fecha) {
        return fecha.getDayOfWeek() != DIA_NO_LABORAL;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocalTime> getHorasLibres(Servicio servicio, LocalDate fecha) {
        List<LocalTime> libres = new ArrayList<>();
        if (fecha.isBefore(LocalDate.now()) || !esDiaLaboral(fecha)) {
            return libres;
        }
        for (LocalTime hora : getHorasInicio(servicio)) {
            if (!esHoraPasada(fecha, hora) && hayDisponibilidad(servicio, null, fecha, hora)) {
                libres.add(hora);
            }
        }
        return libres;
    }

    @Override
    public LocalTime getHoraApertura() {
        return LocalTime.of(APERTURA_MINUTOS / 60, APERTURA_MINUTOS % 60);
    }

    @Override
    public LocalTime getHoraCierre() {
        return LocalTime.of(CIERRE_MINUTOS / 60, CIERRE_MINUTOS % 60);
    }
}
