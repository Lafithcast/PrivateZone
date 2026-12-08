package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.dto.AgendaDia;
import PrivateZone.PrivateZone.repository.CitaRepository;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.service.AgendaPortalException;
import PrivateZone.PrivateZone.service.AgendaPortalService;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgendaPortalServiceImpl implements AgendaPortalService {

    // estados de cita (el estado se guarda como texto en la base de datos)
    static final String PENDIENTE = "PENDIENTE";
    static final String CONFIRMADA = "CONFIRMADA";
    static final String EN_CURSO = "EN_CURSO";
    static final String COMPLETADA = "COMPLETADA";
    static final String CANCELADA = "CANCELADA";

    private static final List<String> ESTADOS = List.of(PENDIENTE, CONFIRMADA, EN_CURSO, COMPLETADA, CANCELADA);

    // transiciones permitidas; COMPLETADA y CANCELADA son finales y no aparecen como origen
    private static final Map<String, List<String>> TRANSICIONES = Map.of(
            PENDIENTE, List.of(CONFIRMADA, CANCELADA),
            CONFIRMADA, List.of(EN_CURSO, CANCELADA),
            EN_CURSO, List.of(COMPLETADA));

    private static final String AUTORIDAD_ESTILISTA = "ROLE_ESTILISTA";
    private static final String AREA_SALON = "SALON";
    private static final Locale LOCALE = Locale.forLanguageTag("es-CR");
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, yyyy", LOCALE);

    private final CitaRepository citaRepository;
    private final ColaboradorRepository colaboradorRepository;

    public AgendaPortalServiceImpl(CitaRepository citaRepository, ColaboradorRepository colaboradorRepository) {
        this.citaRepository = citaRepository;
        this.colaboradorRepository = colaboradorRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AgendaDia getAgenda(LocalDate fecha, String estado, Long especialistaId, Authentication autenticacion) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now();
        boolean soloPropias = esEstilista(autenticacion);

        // citas visibles para el usuario: las suyas si es ESTILISTA, todas las demás veces
        List<Cita> citas;
        if (soloPropias) {
            citas = buscarColaborador(autenticacion)
                    .map(c -> citaRepository.findByFechaAndEspecialistaIdOrderByHoraAsc(dia, c.getId()))
                    .orElse(List.of());
        } else {
            citas = citaRepository.findByFechaOrderByHoraAsc(dia);
        }

        AgendaDia agenda = new AgendaDia();
        agenda.setFecha(dia);
        agenda.setFechaAnterior(dia.minusDays(1));
        agenda.setFechaSiguiente(dia.plusDays(1));
        agenda.setHoy(dia.equals(LocalDate.now()));
        String texto = dia.format(FORMATO_FECHA);
        agenda.setFechaTexto(texto.substring(0, 1).toUpperCase(LOCALE) + texto.substring(1));
        agenda.setSoloPropias(soloPropias);

        String estadoFiltro = estado != null && ESTADOS.contains(estado) ? estado : null;
        Long especialistaFiltro = soloPropias ? null : especialistaId;
        agenda.setEstadoFiltro(estadoFiltro);
        agenda.setEspecialistaFiltro(especialistaFiltro);
        if (!soloPropias) {
            agenda.setEspecialistas(colaboradorRepository.findByAreaOrderByIdAsc(AREA_SALON));
        }

        agenda.setTotal(citas.size());
        for (Cita c : citas) {
            String e = c.getEstado() == null ? "" : c.getEstado();
            switch (e) {
                case PENDIENTE -> agenda.setPendientes(agenda.getPendientes() + 1);
                case CONFIRMADA -> agenda.setConfirmadas(agenda.getConfirmadas() + 1);
                case EN_CURSO -> agenda.setEnCurso(agenda.getEnCurso() + 1);
                case COMPLETADA -> agenda.setCompletadas(agenda.getCompletadas() + 1);
                case CANCELADA -> agenda.setCanceladas(agenda.getCanceladas() + 1);
                default -> { }
            }
            if (estadoFiltro != null && !estadoFiltro.equals(e)) {
                continue;
            }
            if (especialistaFiltro != null
                    && (c.getEspecialista() == null || !especialistaFiltro.equals(c.getEspecialista().getId()))) {
                continue;
            }
            agenda.getCitas().add(fila(c));
        }
        return agenda;
    }

    @Override
    @Transactional
    public Cita cambiarEstado(Long citaId, String nuevoEstado, Authentication autenticacion) {
        Cita cita = citaRepository.findById(citaId)
                .orElseThrow(() -> new AgendaPortalException("agendaPortal.error.citaNoExiste"));
        if (esEstilista(autenticacion) && !esPropia(cita, autenticacion)) {
            throw new AgendaPortalException("agendaPortal.error.ajena");
        }
        if (nuevoEstado == null || !transicionesDesde(cita.getEstado()).contains(nuevoEstado)) {
            throw new AgendaPortalException("agendaPortal.error.transicion");
        }
        cita.setEstado(nuevoEstado);
        return citaRepository.save(cita);
    }

    private AgendaDia.FilaAgenda fila(Cita c) {
        AgendaDia.FilaAgenda f = new AgendaDia.FilaAgenda();
        f.setId(c.getId());
        f.setHora(c.getHora());
        f.setCliente(c.getNombre());
        f.setTelefono(c.getTelefono());
        f.setServicio(c.getServicio().getNombre());
        f.setDuracionMinutos(c.getServicio().getDuracionMinutos());
        f.setEspecialista(c.getEspecialista() != null ? c.getEspecialista().getNombre() : null);
        f.setEstado(c.getEstado());
        f.setEstadoClase(claseEstado(c.getEstado()));
        f.setAcciones(new ArrayList<>(transicionesDesde(c.getEstado())));
        return f;
    }

    private static List<String> transicionesDesde(String estado) {
        return TRANSICIONES.getOrDefault(estado, List.of());
    }

    private static String claseEstado(String estado) {
        if (estado == null) {
            return "pz-res-otro";
        }
        return switch (estado) {
            case PENDIENTE -> "pz-res-pendiente";
            case CONFIRMADA -> "pz-res-confirmada";
            case EN_CURSO -> "pz-res-curso";
            case COMPLETADA -> "pz-res-completada";
            case CANCELADA -> "pz-res-cancelada";
            default -> "pz-res-otro";
        };
    }

    // el rol Estilista llega como autoridad ROLE_<nombre del rol>; se compara sin importar mayúsculas
    private static boolean esEstilista(Authentication autenticacion) {
        if (autenticacion == null) {
            return false;
        }
        for (GrantedAuthority a : autenticacion.getAuthorities()) {
            if (AUTORIDAD_ESTILISTA.equalsIgnoreCase(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private Optional<Colaborador> buscarColaborador(Authentication autenticacion) {
        return colaboradorRepository.findByCorreo(autenticacion.getName());
    }

    // la cita es del usuario si su especialista es el colaborador autenticado
    private boolean esPropia(Cita cita, Authentication autenticacion) {
        if (cita.getEspecialista() == null) {
            return false;
        }
        return buscarColaborador(autenticacion)
                .map(c -> c.getId().equals(cita.getEspecialista().getId()))
                .orElse(false);
    }
}
