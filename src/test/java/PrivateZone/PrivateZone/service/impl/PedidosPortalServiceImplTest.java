package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.ReservaMesa;
import PrivateZone.PrivateZone.dto.PedidosDia;
import PrivateZone.PrivateZone.repository.PedidoRepository;
import PrivateZone.PrivateZone.repository.ReservaMesaRepository;
import PrivateZone.PrivateZone.service.CafeException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PedidosPortalServiceImplTest {

    private static final ZoneId ZONA = ZoneId.of("America/Costa_Rica");
    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    private PedidoRepository pedidos;
    private ReservaMesaRepository reservas;
    private PedidosPortalServiceImpl servicio;

    @BeforeEach
    void preparar() {
        pedidos = mock(PedidoRepository.class);
        reservas = mock(ReservaMesaRepository.class);
        Clock reloj = Clock.fixed(HOY.atTime(10, 0).atZone(ZONA).toInstant(), ZONA);
        servicio = new PedidosPortalServiceImpl(pedidos, reservas, reloj);
    }

    private static Pedido pedido(String estado, int total) {
        Pedido p = new Pedido();
        p.setEstado(estado);
        p.setTotal(total);
        return p;
    }

    private static ReservaMesa reserva(String estado, int personas) {
        ReservaMesa r = new ReservaMesa();
        r.setEstado(estado);
        r.setPersonas(personas);
        return r;
    }

    @Test
    void sinFechaMuestraHoyYCalculaLosConteos() {
        when(pedidos.findByFechaOrderByHoraRetiroAscIdAsc(HOY)).thenReturn(List.of(
                pedido("COMPLETADA", 7100), pedido("COMPLETADA", 5800), pedido("PENDIENTE", 2900), pedido("CANCELADA", 4000)));
        when(reservas.findByFechaOrderByHoraAsc(HOY)).thenReturn(List.of(
                reserva("PENDIENTE", 2), reserva("CONFIRMADA", 4), reserva("CANCELADA", 6)));

        PedidosDia dia = servicio.getDia(null);

        assertEquals(HOY, dia.getFecha());
        assertTrue(dia.isHoy());
        assertEquals(HOY.minusDays(1), dia.getFechaAnterior());
        assertEquals(1, dia.getPedidosPendientes());
        assertEquals(2, dia.getPedidosCompletados());
        assertEquals(12900, dia.getVentasCompletadas());
        assertEquals(1, dia.getReservasPendientes());
        assertEquals(6, dia.getPersonasEsperadas());
    }

    @Test
    void otraFechaNoEsHoy() {
        LocalDate manana = HOY.plusDays(1);
        when(pedidos.findByFechaOrderByHoraRetiroAscIdAsc(manana)).thenReturn(List.of());
        when(reservas.findByFechaOrderByHoraAsc(manana)).thenReturn(List.of());
        PedidosDia dia = servicio.getDia(manana);
        assertEquals(manana, dia.getFecha());
        assertFalse(dia.isHoy());
    }

    @Test
    void elPedidoAvanzaDePendienteAConfirmadoYACompletado() {
        Pedido p = pedido("PENDIENTE", 2900);
        when(pedidos.findById(1L)).thenReturn(Optional.of(p));

        servicio.cambiarEstadoPedido(1L, "CONFIRMADA");
        assertEquals("CONFIRMADA", p.getEstado());
        servicio.cambiarEstadoPedido(1L, "COMPLETADA");
        assertEquals("COMPLETADA", p.getEstado());
    }

    @Test
    void noSeSaltanEstadosNiSeReabrenLosFinales() {
        when(pedidos.findById(1L)).thenReturn(Optional.of(pedido("PENDIENTE", 2900)));
        CafeException salto = assertThrows(CafeException.class, () -> servicio.cambiarEstadoPedido(1L, "COMPLETADA"));
        assertEquals("pedidosPortal.error.transicion", salto.getClaves().get(0));

        when(reservas.findById(2L)).thenReturn(Optional.of(reserva("CANCELADA", 2)));
        assertThrows(CafeException.class, () -> servicio.cambiarEstadoReserva(2L, "CONFIRMADA"));
        assertThrows(CafeException.class, () -> servicio.cambiarEstadoReserva(2L, null));
        verify(pedidos, never()).save(any());
        verify(reservas, never()).save(any());
    }

    @Test
    void laReservaSePuedeCancelarMientrasNoEsteCompletada() {
        ReservaMesa r = reserva("CONFIRMADA", 2);
        when(reservas.findById(2L)).thenReturn(Optional.of(r));
        servicio.cambiarEstadoReserva(2L, "CANCELADA");
        assertEquals("CANCELADA", r.getEstado());
        verify(reservas).save(r);
    }

    @Test
    void idInexistenteOVacioDaError() {
        when(pedidos.findById(99L)).thenReturn(Optional.empty());
        assertEquals("pedidosPortal.error.pedidoNoExiste",
                assertThrows(CafeException.class, () -> servicio.cambiarEstadoPedido(99L, "CONFIRMADA")).getClaves().get(0));
        assertEquals("pedidosPortal.error.reservaNoExiste",
                assertThrows(CafeException.class, () -> servicio.cambiarEstadoReserva(null, "CONFIRMADA")).getClaves().get(0));
    }
}
