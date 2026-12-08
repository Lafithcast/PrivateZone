package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.AgendaDia;
import PrivateZone.PrivateZone.repository.CitaRepository;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.service.AgendaPortalException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class AgendaPortalServiceImplTest {

    private static final LocalDate DIA = LocalDate.of(2026, 10, 3);

    private CitaRepository citaRepository;
    private ColaboradorRepository colaboradorRepository;
    private AgendaPortalServiceImpl service;
    private Colaborador daysi;
    private Colaborador roxana;
    private Authentication admin;
    private Authentication estilista;

    @BeforeEach
    void preparar() {
        citaRepository = mock(CitaRepository.class);
        colaboradorRepository = mock(ColaboradorRepository.class);
        service = new AgendaPortalServiceImpl(citaRepository, colaboradorRepository);

        daysi = colaborador(3L, "Daysi Araya");
        roxana = colaborador(5L, "Roxana Alfaro");
        admin = new UsernamePasswordAuthenticationToken("admin@privatezone.cr", "x",
                List.of(new SimpleGrantedAuthority("ROLE_Administrador")));
        estilista = new UsernamePasswordAuthenticationToken("daysi@privatezone.cr", "x",
                List.of(new SimpleGrantedAuthority("ROLE_Estilista")));
        when(colaboradorRepository.findByCorreo("daysi@privatezone.cr")).thenReturn(Optional.of(daysi));
        when(citaRepository.save(any(Cita.class))).thenAnswer(i -> i.getArgument(0));
    }

    private Colaborador colaborador(Long id, String nombre) {
        Colaborador c = new Colaborador();
        c.setId(id);
        c.setNombre(nombre);
        return c;
    }

    private Cita cita(Long id, Colaborador especialista, String estado, int hora) {
        Servicio s = new Servicio();
        s.setNombre("Corte");
        s.setDuracionMinutos(45);
        Cita c = new Cita();
        c.setId(id);
        c.setServicio(s);
        c.setEspecialista(especialista);
        c.setNombre("Cliente " + id);
        c.setTelefono("8888-0000");
        c.setFecha(DIA);
        c.setHora(LocalTime.of(hora, 0));
        c.setEstado(estado);
        return c;
    }

    private void existe(Cita c) {
        when(citaRepository.findById(c.getId())).thenReturn(Optional.of(c));
    }

    private String clave(Runnable accion) {
        return assertThrows(AgendaPortalException.class, accion::run).getClave();
    }

    @Test
    void transicionesValidas() {
        String[][] casos = {
            {"PENDIENTE", "CONFIRMADA"}, {"PENDIENTE", "CANCELADA"},
            {"CONFIRMADA", "EN_CURSO"}, {"CONFIRMADA", "CANCELADA"},
            {"EN_CURSO", "COMPLETADA"}};
        for (String[] caso : casos) {
            Cita c = cita(1L, daysi, caso[0], 9);
            existe(c);
            assertEquals(caso[1], service.cambiarEstado(1L, caso[1], admin).getEstado());
        }
    }

    @Test
    void transicionesInvalidas() {
        String[][] casos = {
            {"PENDIENTE", "EN_CURSO"}, {"PENDIENTE", "COMPLETADA"}, {"PENDIENTE", "PENDIENTE"},
            {"CONFIRMADA", "COMPLETADA"}, {"CONFIRMADA", "PENDIENTE"},
            {"EN_CURSO", "CANCELADA"}, {"EN_CURSO", "CONFIRMADA"}};
        for (String[] caso : casos) {
            Cita c = cita(1L, daysi, caso[0], 9);
            existe(c);
            assertEquals("agendaPortal.error.transicion", clave(() -> service.cambiarEstado(1L, caso[1], admin)));
            assertEquals(caso[0], c.getEstado());
        }
    }

    @Test
    void estadosFinalesNoTienenSalida() {
        for (String final_ : List.of("COMPLETADA", "CANCELADA")) {
            for (String destino : List.of("PENDIENTE", "CONFIRMADA", "EN_CURSO", "COMPLETADA", "CANCELADA")) {
                Cita c = cita(1L, daysi, final_, 9);
                existe(c);
                assertEquals("agendaPortal.error.transicion", clave(() -> service.cambiarEstado(1L, destino, admin)));
            }
        }
        verify(citaRepository, never()).save(any());
    }

    @Test
    void estadoNuloOInexistenteEsTransicionInvalida() {
        existe(cita(1L, daysi, "PENDIENTE", 9));
        assertEquals("agendaPortal.error.transicion", clave(() -> service.cambiarEstado(1L, null, admin)));
        assertEquals("agendaPortal.error.transicion", clave(() -> service.cambiarEstado(1L, "NADA", admin)));
    }

    @Test
    void citaInexistente() {
        when(citaRepository.findById(99L)).thenReturn(Optional.empty());
        assertEquals("agendaPortal.error.citaNoExiste", clave(() -> service.cambiarEstado(99L, "CONFIRMADA", admin)));
    }

    @Test
    void estilistaCambiaSuPropiaCita() {
        Cita c = cita(1L, daysi, "PENDIENTE", 9);
        existe(c);
        assertEquals("CONFIRMADA", service.cambiarEstado(1L, "CONFIRMADA", estilista).getEstado());
    }

    @Test
    void estilistaNoPuedeCambiarCitaAjena() {
        Cita ajena = cita(2L, roxana, "PENDIENTE", 9);
        existe(ajena);
        assertEquals("agendaPortal.error.ajena", clave(() -> service.cambiarEstado(2L, "CONFIRMADA", estilista)));
        assertEquals("PENDIENTE", ajena.getEstado());
        verify(citaRepository, never()).save(any());
    }

    @Test
    void estilistaNoPuedeCambiarCitaSinEspecialista() {
        existe(cita(3L, null, "PENDIENTE", 9));
        assertEquals("agendaPortal.error.ajena", clave(() -> service.cambiarEstado(3L, "CONFIRMADA", estilista)));
    }

    @Test
    void otrosRolesCambianCualquierCita() {
        Cita c = cita(2L, roxana, "PENDIENTE", 9);
        existe(c);
        assertEquals("CONFIRMADA", service.cambiarEstado(2L, "CONFIRMADA", admin).getEstado());
    }

    @Test
    void estilistaSoloVeSusCitas() {
        when(citaRepository.findByFechaAndEspecialistaIdOrderByHoraAsc(DIA, 3L))
                .thenReturn(List.of(cita(1L, daysi, "PENDIENTE", 9)));
        AgendaDia agenda = service.getAgenda(DIA, null, 5L, estilista);
        assertTrue(agenda.isSoloPropias());
        assertEquals(1, agenda.getCitas().size());
        assertEquals(1, agenda.getTotal());
        // el filtro de especialista se ignora para el estilista
        assertEquals(null, agenda.getEspecialistaFiltro());
        verify(citaRepository, never()).findByFechaOrderByHoraAsc(any());
    }

    @Test
    void estilistaSinColaboradorNoVeNada() {
        Authentication otra = new UsernamePasswordAuthenticationToken("nadie@privatezone.cr", "x",
                List.of(new SimpleGrantedAuthority("ROLE_Estilista")));
        when(colaboradorRepository.findByCorreo("nadie@privatezone.cr")).thenReturn(Optional.empty());
        AgendaDia agenda = service.getAgenda(DIA, null, null, otra);
        assertEquals(0, agenda.getTotal());
        assertTrue(agenda.getCitas().isEmpty());
    }

    @Test
    void agendaCuentaPorEstado() {
        when(citaRepository.findByFechaOrderByHoraAsc(DIA)).thenReturn(List.of(
                cita(1L, daysi, "PENDIENTE", 8), cita(2L, daysi, "PENDIENTE", 9),
                cita(3L, roxana, "CONFIRMADA", 10), cita(4L, roxana, "EN_CURSO", 11),
                cita(5L, null, "COMPLETADA", 12), cita(6L, daysi, "CANCELADA", 13)));
        AgendaDia agenda = service.getAgenda(DIA, null, null, admin);
        assertEquals(6, agenda.getTotal());
        assertEquals(2, agenda.getPendientes());
        assertEquals(1, agenda.getConfirmadas());
        assertEquals(1, agenda.getEnCurso());
        assertEquals(1, agenda.getCompletadas());
        assertEquals(1, agenda.getCanceladas());
        assertEquals(6, agenda.getCitas().size());
        // cita sin especialista y acciones según el estado
        assertEquals(null, agenda.getCitas().get(4).getEspecialista());
        assertEquals(List.of("CONFIRMADA", "CANCELADA"), agenda.getCitas().get(0).getAcciones());
        assertTrue(agenda.getCitas().get(4).getAcciones().isEmpty());
    }

    @Test
    void filtrosNoAfectanLosConteos() {
        when(citaRepository.findByFechaOrderByHoraAsc(DIA)).thenReturn(List.of(
                cita(1L, daysi, "PENDIENTE", 8), cita(2L, roxana, "PENDIENTE", 9), cita(3L, roxana, "CONFIRMADA", 10)));
        AgendaDia porEstado = service.getAgenda(DIA, "PENDIENTE", null, admin);
        assertEquals(2, porEstado.getCitas().size());
        assertEquals(3, porEstado.getTotal());
        AgendaDia porEspecialista = service.getAgenda(DIA, null, 5L, admin);
        assertEquals(2, porEspecialista.getCitas().size());
        AgendaDia ambos = service.getAgenda(DIA, "CONFIRMADA", 5L, admin);
        assertEquals(1, ambos.getCitas().size());
        // un estado desconocido se ignora
        assertEquals(3, service.getAgenda(DIA, "XYZ", null, admin).getCitas().size());
    }
}
