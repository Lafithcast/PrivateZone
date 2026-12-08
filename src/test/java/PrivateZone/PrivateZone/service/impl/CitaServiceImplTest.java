package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.repository.CitaRepository;
import PrivateZone.PrivateZone.service.AgendaException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CitaServiceImplTest {

    private static final LocalDate FECHA = LocalDate.now().plusDays(3);
    private static final LocalTime HORA = LocalTime.of(10, 0);

    private CitaRepository repo;
    private CitaServiceImpl service;
    private Servicio servicio;

    @BeforeEach
    void preparar() {
        repo = mock(CitaRepository.class);
        service = new CitaServiceImpl(repo);
        servicio = new Servicio();
        servicio.setId(1L);
        servicio.setDuracionMinutos(60);
    }

    private Colaborador especialista(Long id, String estado) {
        Colaborador c = new Colaborador();
        c.setId(id);
        c.setEstado(estado);
        servicio.getEspecialistas().add(c);
        return c;
    }

    // cita existente de 60 minutos que empieza a la hora dada
    private Cita citaExistente(LocalTime hora) {
        Cita c = new Cita();
        c.setServicio(servicio);
        c.setFecha(FECHA);
        c.setHora(hora);
        return c;
    }

    private void ocupar(Long especialistaId, LocalTime hora) {
        when(repo.findByEspecialistaIdAndFechaAndEstadoNot(especialistaId, FECHA, "CANCELADA"))
                .thenReturn(List.of(citaExistente(hora)));
    }

    @Test
    void citaCanceladaNoBloquea() {
        // el repositorio ya excluye las CANCELADAS, así que no devuelve nada
        when(repo.findByEspecialistaIdAndFechaAndEstadoNot(1L, FECHA, "CANCELADA")).thenReturn(List.of());
        assertFalse(service.especialistaOcupado(1L, FECHA, HORA, 60));
        verify(repo).findByEspecialistaIdAndFechaAndEstadoNot(1L, FECHA, "CANCELADA");
    }

    @Test
    void traslapeBloquea() {
        ocupar(1L, LocalTime.of(10, 30));
        assertTrue(service.especialistaOcupado(1L, FECHA, HORA, 60));
    }

    @Test
    void citaContiguaNoBloquea() {
        ocupar(1L, LocalTime.of(11, 0));
        assertFalse(service.especialistaOcupado(1L, FECHA, HORA, 60));
    }

    @Test
    void asignacionAutomaticaElijePrimeraLibre() {
        especialista(3L, "ACTIVO");
        especialista(1L, "ACTIVO");
        Colaborador segunda = especialista(2L, "ACTIVO");
        ocupar(1L, HORA);
        when(repo.findByEspecialistaIdAndFechaAndEstadoNot(eq(2L), any(), any())).thenReturn(List.of());
        Optional<Colaborador> libre = service.buscarEspecialistaLibre(servicio, FECHA, HORA);
        assertTrue(libre.isPresent());
        assertEquals(segunda.getId(), libre.get().getId());
    }

    @Test
    void asignacionAutomaticaVaciaSiTodasOcupadas() {
        especialista(1L, "ACTIVO");
        especialista(2L, "ACTIVO");
        ocupar(1L, HORA);
        ocupar(2L, HORA);
        assertTrue(service.buscarEspecialistaLibre(servicio, FECHA, HORA).isEmpty());
    }

    @Test
    void asignacionIgnoraInactivas() {
        especialista(1L, "INACTIVO");
        especialista(2L, "ACTIVO");
        when(repo.findByEspecialistaIdAndFechaAndEstadoNot(anyLong(), any(), any())).thenReturn(List.of());
        assertEquals(2L, service.buscarEspecialistaLibre(servicio, FECHA, HORA).get().getId());
    }

    @Test
    void agendarSinPreferenciaAsignaEspecialista() {
        Colaborador primera = especialista(1L, "ACTIVO");
        when(repo.findByEspecialistaIdAndFechaAndEstadoNot(anyLong(), any(), any())).thenReturn(List.of());
        when(repo.save(any(Cita.class))).thenAnswer(i -> i.getArgument(0));
        Cita cita = citaExistente(HORA);
        Cita guardada = service.agendar(cita);
        assertEquals(primera.getId(), guardada.getEspecialista().getId());
    }

    @Test
    void agendarSinPreferenciaFallaSiTodasOcupadas() {
        especialista(1L, "ACTIVO");
        ocupar(1L, HORA);
        AgendaException e = assertThrows(AgendaException.class, () -> service.agendar(citaExistente(HORA)));
        assertEquals("agenda.error.sinEspecialistaLibre", e.getClave());
        verify(repo, never()).save(any());
    }

    @Test
    void agendarSinEspecialistasNoRevisaDisponibilidad() {
        when(repo.save(any(Cita.class))).thenAnswer(i -> i.getArgument(0));
        Cita guardada = service.agendar(citaExistente(HORA));
        assertEquals(null, guardada.getEspecialista());
    }

    @Test
    void horaPasadaSoloAplicaHoy() {
        assertFalse(service.esHoraPasada(LocalDate.now().plusDays(1), LocalTime.of(0, 0)));
        assertFalse(service.esHoraPasada(LocalDate.now(), LocalTime.of(23, 59, 59)));
    }
}
