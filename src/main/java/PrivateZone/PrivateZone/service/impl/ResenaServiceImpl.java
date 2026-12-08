package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Resena;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.ResenaForm;
import PrivateZone.PrivateZone.dto.ResenaResumen;
import PrivateZone.PrivateZone.dto.ResenasModeracion;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.ResenaPromedio;
import PrivateZone.PrivateZone.repository.ResenaRepository;
import PrivateZone.PrivateZone.repository.ServicioRepository;
import PrivateZone.PrivateZone.security.ColaboradorUserDetailsService;
import PrivateZone.PrivateZone.security.Permisos;
import PrivateZone.PrivateZone.service.ResenaException;
import PrivateZone.PrivateZone.service.ResenaService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResenaServiceImpl implements ResenaService {

    // estados de reseña (se guardan como texto en la base de datos)
    static final String PENDIENTE = "PENDIENTE";
    static final String APROBADA = "APROBADA";
    static final String RECHAZADA = "RECHAZADA";
    static final String TODAS = "TODAS";

    // transiciones permitidas: se puede volver a rechazar una aprobada; RECHAZADA es final
    private static final Map<String, List<String>> TRANSICIONES = Map.of(
            PENDIENTE, List.of(APROBADA, RECHAZADA),
            APROBADA, List.of(RECHAZADA));

    private static final int MAX_NOMBRE = 80;
    private static final int MAX_COMENTARIO = 500;
    private static final int MIN_CALIFICACION = 1;
    private static final int MAX_CALIFICACION = 5;

    // roles que moderan reseñas
    private static final List<String> ROLES_MODERACION = List.of(Permisos.ADMIN, Permisos.SUPERVISOR, Permisos.RECEPCIONISTA);

    private final ResenaRepository resenaRepository;
    private final ServicioRepository servicioRepository;
    private final ColaboradorRepository colaboradorRepository;

    public ResenaServiceImpl(ResenaRepository resenaRepository, ServicioRepository servicioRepository,
            ColaboradorRepository colaboradorRepository) {
        this.resenaRepository = resenaRepository;
        this.servicioRepository = servicioRepository;
        this.colaboradorRepository = colaboradorRepository;
    }

    @Override
    @Transactional
    public Optional<Resena> crear(Long servicioId, ResenaForm form) {
        // un bot llenó el campo señuelo: no se guarda nada y quien llama responde como si hubiera salido bien
        if (form.getWeb() != null && !form.getWeb().isBlank()) {
            return Optional.empty();
        }
        Servicio servicio = servicioId == null ? null : servicioRepository.findById(servicioId).orElse(null);
        if (servicio == null || !servicio.isDisponible()) {
            throw new ResenaException("resenas.error.servicio");
        }

        String nombre = form.getNombre() == null ? "" : form.getNombre().trim();
        String comentario = form.getComentario() == null ? "" : form.getComentario().trim();
        Integer calificacion = form.getCalificacion();
        List<String> errores = new ArrayList<>();
        if (nombre.isEmpty() || nombre.length() > MAX_NOMBRE) {
            errores.add("resenas.error.nombre");
        }
        if (calificacion == null || calificacion < MIN_CALIFICACION || calificacion > MAX_CALIFICACION) {
            errores.add("resenas.error.calificacion");
        }
        if (comentario.isEmpty() || comentario.length() > MAX_COMENTARIO) {
            errores.add("resenas.error.comentario");
        }
        if (!errores.isEmpty()) {
            throw new ResenaException(errores);
        }

        Resena resena = new Resena();
        resena.setServicio(servicio);
        resena.setNombre(nombre);
        resena.setCalificacion(calificacion);
        resena.setComentario(comentario);
        resena.setEstado(PENDIENTE);
        resena.setCreadaEn(LocalDateTime.now());
        return Optional.of(resenaRepository.save(resena));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Resena> getAprobadas(Long servicioId) {
        return resenaRepository.findByServicioIdAndEstadoOrderByCreadaEnDescIdDesc(servicioId, APROBADA);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ResenaResumen> getResumenPorServicio() {
        Map<Long, ResenaResumen> resumen = new HashMap<>();
        for (ResenaPromedio p : resenaRepository.resumenAprobadas()) {
            resumen.put(p.getServicioId(), new ResenaResumen(p.getPromedio(), p.getCantidad()));
        }
        return resumen;
    }

    @Override
    @Transactional(readOnly = true)
    public ResenasModeracion getModeracion(String filtro) {
        String aplicado = APROBADA.equals(filtro) || RECHAZADA.equals(filtro) || TODAS.equals(filtro) ? filtro : PENDIENTE;
        ResenasModeracion moderacion = new ResenasModeracion();
        moderacion.setFiltro(aplicado);
        moderacion.setPendientes(resenaRepository.countByEstado(PENDIENTE));
        moderacion.setAprobadas(resenaRepository.countByEstado(APROBADA));
        moderacion.setRechazadas(resenaRepository.countByEstado(RECHAZADA));
        moderacion.setTotal(moderacion.getPendientes() + moderacion.getAprobadas() + moderacion.getRechazadas());

        List<Resena> resenas = TODAS.equals(aplicado)
                ? resenaRepository.findAllByOrderByCreadaEnDescIdDesc()
                : resenaRepository.findByEstadoOrderByCreadaEnDescIdDesc(aplicado);
        for (Resena r : resenas) {
            ResenasModeracion.Fila fila = new ResenasModeracion.Fila();
            fila.setResena(r);
            fila.setEstadoClase(claseEstado(r.getEstado()));
            fila.setAcciones(new ArrayList<>(TRANSICIONES.getOrDefault(r.getEstado(), List.of())));
            moderacion.getResenas().add(fila);
        }
        return moderacion;
    }

    @Override
    @Transactional
    public Resena cambiarEstado(Long id, String nuevoEstado, Authentication autenticacion) {
        Resena resena = resenaRepository.findById(id)
                .orElseThrow(() -> new ResenaException("resenasPortal.error.noExiste"));
        if (nuevoEstado == null || !TRANSICIONES.getOrDefault(resena.getEstado(), List.of()).contains(nuevoEstado)) {
            throw new ResenaException("resenasPortal.error.transicion");
        }
        Colaborador moderador = autenticacion == null ? null
                : colaboradorRepository.findByCorreo(autenticacion.getName()).orElse(null);
        if (moderador == null) {
            throw new ResenaException("resenasPortal.error.moderador");
        }
        resena.setEstado(nuevoEstado);
        resena.setModeradaPor(moderador);
        resena.setModeradaEn(LocalDateTime.now());
        return resenaRepository.save(resena);
    }

    @Override
    public boolean puedeModerar(Authentication autenticacion) {
        if (autenticacion == null) {
            return false;
        }
        for (GrantedAuthority a : autenticacion.getAuthorities()) {
            for (String rol : ROLES_MODERACION) {
                if ((ColaboradorUserDetailsService.PREFIJO_ROL + rol).equals(a.getAuthority())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String claseEstado(String estado) {
        if (APROBADA.equals(estado)) {
            return "pz-res-confirmada";
        }
        if (RECHAZADA.equals(estado)) {
            return "pz-res-cancelada";
        }
        return "pz-res-pendiente";
    }
}
