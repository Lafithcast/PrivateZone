package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import PrivateZone.PrivateZone.domain.ReservaMesa;
import PrivateZone.PrivateZone.repository.ReservaMesaRepository;
import PrivateZone.PrivateZone.service.CafeException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReservaMesaServiceImplTest {

    private static final ZoneId ZONA = ZoneId.of("America/Costa_Rica");
    // miércoles 9 de diciembre de 2026, 10:00
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 9, 10, 0);

    private ReservaMesaRepository repositorio;
    private ReservaMesaServiceImpl servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(ReservaMesaRepository.class);
        Clock reloj = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
        servicio = new ReservaMesaServiceImpl(repositorio, reloj);
    }

    private static ReservaMesa valida() {
        ReservaMesa r = new ReservaMesa();
        r.setNombre("  Ana Mora ");
        r.setTelefono("+506 8888 1234");
        r.setFecha(LocalDate.of(2026, 12, 10));
        r.setHora(LocalTime.of(9, 30));
        r.setPersonas(4);
        return r;
    }

    private CafeException fallaCon(ReservaMesa r) {
        CafeException e = assertThrows(CafeException.class, () -> servicio.guardar(r));
        verify(repositorio, never()).save(any());
        return e;
    }

    @Test
    void guardaUnaReservaValidaNormalizandoDatos() {
        ReservaMesa r = valida();
        r.setId(99L);
        r.setEstado("COMPLETADA");

        servicio.guardar(r);

        verify(repositorio).save(r);
        assertNull(r.getId());
        assertEquals("PENDIENTE", r.getEstado());
        assertEquals("Ana Mora", r.getNombre());
        assertEquals("8888-1234", r.getTelefono());
    }

    @Test
    void formularioVacioDevuelveTodosLosErroresSinGuardar() {
        CafeException e = fallaCon(new ReservaMesa());
        assertTrue(e.getClaves().containsAll(java.util.List.of(
                "cafepag.reserva.error.nombre", "cafepag.reserva.error.telefono",
                "cafepag.reserva.error.fecha", "cafepag.reserva.error.hora",
                "cafepag.reserva.error.personas")));
    }

    @Test
    void rechazaFechaPasada() {
        ReservaMesa r = valida();
        r.setFecha(LocalDate.of(2026, 12, 8));
        assertTrue(fallaCon(r).getClaves().contains("cafepag.reserva.error.fechaPasada"));
    }

    @Test
    void rechazaDomingo() {
        ReservaMesa r = valida();
        r.setFecha(LocalDate.of(2026, 12, 13));
        assertTrue(fallaCon(r).getClaves().contains("cafepag.reserva.error.domingo"));
    }

    @Test
    void rechazaHorasFueraDeHorario() {
        ReservaMesa temprano = valida();
        temprano.setHora(LocalTime.of(7, 50));
        assertTrue(fallaCon(temprano).getClaves().contains("cafepag.reserva.error.horario"));

        ReservaMesa alCierre = valida();
        alCierre.setHora(LocalTime.of(17, 0));
        assertTrue(fallaCon(alCierre).getClaves().contains("cafepag.reserva.error.horario"));
    }

    @Test
    void hoyRechazaUnaHoraQueYaPaso() {
        ReservaMesa r = valida();
        r.setFecha(AHORA.toLocalDate());
        r.setHora(LocalTime.of(9, 0));
        assertTrue(fallaCon(r).getClaves().contains("cafepag.reserva.error.horaPasada"));
    }

    @Test
    void rechazaPersonasFueraDeRango() {
        ReservaMesa muchas = valida();
        muchas.setPersonas(99);
        assertTrue(fallaCon(muchas).getClaves().contains("cafepag.reserva.error.personas"));

        ReservaMesa ninguna = valida();
        ninguna.setPersonas(0);
        assertTrue(fallaCon(ninguna).getClaves().contains("cafepag.reserva.error.personas"));
    }

    @Test
    void rechazaTelefonosInvalidos() {
        for (String telefono : new String[] {"123", "abcdefgh", "8888-12345", "+1 555 1234 567"}) {
            ReservaMesa r = valida();
            r.setTelefono(telefono);
            assertTrue(fallaCon(r).getClaves().contains("cafepag.reserva.error.telefono"), telefono);
        }
    }
}
