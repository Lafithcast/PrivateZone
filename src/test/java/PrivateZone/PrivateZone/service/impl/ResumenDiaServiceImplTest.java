package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.ReservaMesa;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.ResumenDia;
import PrivateZone.PrivateZone.repository.CitaRepository;
import PrivateZone.PrivateZone.repository.PedidoRepository;
import PrivateZone.PrivateZone.repository.PromocionRepository;
import PrivateZone.PrivateZone.repository.ReservaMesaRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ResumenDiaServiceImplTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    private CitaRepository citas;
    private ReservaMesaRepository reservas;
    private PromocionRepository promociones;
    private PedidoRepository pedidos;
    private ResumenDiaServiceImpl servicio;

    @BeforeEach
    void preparar() {
        citas = mock(CitaRepository.class);
        reservas = mock(ReservaMesaRepository.class);
        promociones = mock(PromocionRepository.class);
        pedidos = mock(PedidoRepository.class);
        servicio = new ResumenDiaServiceImpl(citas, reservas, promociones, pedidos);
        // por defecto todo vacío (también la semana anterior)
        when(citas.findByFechaOrderByHoraAsc(any())).thenReturn(List.of());
        when(reservas.findByFechaOrderByHoraAsc(any())).thenReturn(List.of());
        when(pedidos.findByFechaOrderByHoraRetiroAscIdAsc(any())).thenReturn(List.of());
        when(promociones.findByActivaTrueOrderByOrdenAsc()).thenReturn(List.of());
    }

    private static Cita cita(String hora, int precio, String estado, String telefono) {
        Servicio s = new Servicio("Corte", null, 45, precio, null);
        Cita c = new Cita();
        c.setServicio(s);
        c.setNombre("Cliente");
        c.setTelefono(telefono);
        c.setHora(LocalTime.parse(hora));
        c.setEstado(estado);
        return c;
    }

    private static Pedido pedido(String hora, int total, String estado, String telefono) {
        Pedido p = new Pedido();
        p.setHoraRetiro(LocalTime.parse(hora));
        p.setTotal(total);
        p.setEstado(estado);
        p.setTelefono(telefono);
        return p;
    }

    @Test
    void ventasDelCafeSalenDeLosPedidosCompletados() {
        when(pedidos.findByFechaOrderByHoraRetiroAscIdAsc(HOY)).thenReturn(List.of(
                pedido("08:30", 7100, "COMPLETADA", "8888-1111"),
                pedido("09:15", 5800, "COMPLETADA", "8888-2222"),
                pedido("12:05", 5200, "CONFIRMADA", "8888-3333"),
                pedido("15:30", 2900, "CANCELADA", "8888-4444")));

        ResumenDia r = servicio.getResumen(HOY);

        assertEquals(12900, r.getVentasCafe());
        assertEquals(2, r.getPedidosCompletados());
        assertEquals(6450L, r.getTicketCafe());
        assertEquals(12900, r.getVentasTotal());
        assertNull(r.getTicketSalon());
    }

    @Test
    void elTicketDelSalonEsElPromedioDeLasCitasCompletadas() {
        when(citas.findByFechaOrderByHoraAsc(HOY)).thenReturn(List.of(
                cita("09:00", 8000, "COMPLETADA", "8888-1111"),
                cita("10:00", 15000, "COMPLETADA", "8888-2222"),
                cita("11:00", 7000, "COMPLETADA", "8888-3333"),
                cita("12:00", 22000, "PENDIENTE", "8888-4444")));

        ResumenDia r = servicio.getResumen(HOY);

        assertEquals(30000, r.getVentasSalon());
        assertEquals(3, r.getCitasCompletadasSalon());
        assertEquals(10000L, r.getTicketSalon());
        assertEquals(1, r.getPendientes());
    }

    @Test
    void lasVentasSeAgrupanPorHoraDe8A17() {
        when(pedidos.findByFechaOrderByHoraRetiroAscIdAsc(HOY)).thenReturn(List.of(
                pedido("08:30", 7100, "COMPLETADA", "1"),
                pedido("08:55", 1000, "COMPLETADA", "2"),
                pedido("16:59", 500, "COMPLETADA", "3"),
                pedido("17:30", 9999, "COMPLETADA", "4"))); // fuera del horario: no se grafica
        when(citas.findByFechaOrderByHoraAsc(HOY)).thenReturn(List.of(cita("10:15", 8000, "COMPLETADA", "5")));

        ResumenDia r = servicio.getResumen(HOY);

        assertEquals(9, r.getHorasGrafico().size());
        assertEquals("8:00", r.getHorasGrafico().get(0));
        assertEquals(List.of(8100L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 500L), r.getVentasPorHoraCafe());
        assertEquals(8000L, r.getVentasPorHoraSalon().get(2));
        // la venta fuera del horario sí cuenta en el total del día
        assertEquals(18599, r.getVentasCafe());
    }

    @Test
    void losClientesAtendidosIncluyenPedidosSinRepetirTelefonos() {
        when(citas.findByFechaOrderByHoraAsc(HOY)).thenReturn(List.of(cita("09:00", 8000, "COMPLETADA", "8888-1111")));
        when(pedidos.findByFechaOrderByHoraRetiroAscIdAsc(HOY)).thenReturn(List.of(
                pedido("10:00", 2600, "COMPLETADA", "88881111"),
                pedido("11:00", 2600, "COMPLETADA", "8888-2222")));
        when(pedidos.findByFechaOrderByHoraRetiroAscIdAsc(HOY.minusWeeks(1))).thenReturn(List.of(
                pedido("10:00", 2600, "COMPLETADA", "8888-9999")));

        ResumenDia r = servicio.getResumen(HOY);

        assertEquals(2, r.getClientesAtendidos());
        assertEquals(100, r.getVariacionClientes());
    }

    @Test
    void lasFilasLlevanCodigosParaTraducirlosEnLaPlantilla() {
        ReservaMesa mesa = new ReservaMesa();
        mesa.setNombre("Mesa");
        mesa.setTelefono("8888-0000");
        mesa.setHora(LocalTime.of(9, 30));
        mesa.setPersonas(4);
        mesa.setEstado("CONFIRMADA");
        when(reservas.findByFechaOrderByHoraAsc(HOY)).thenReturn(List.of(mesa));
        when(citas.findByFechaOrderByHoraAsc(HOY)).thenReturn(List.of(cita("09:00", 8000, "en curso", "1")));

        ResumenDia r = servicio.getResumen(HOY);

        ResumenDia.FilaCita salon = r.getCitas().get(0);
        assertEquals("SALON", salon.getArea());
        assertEquals("EN_CURSO", salon.getEstado());
        assertNull(salon.getEspecialista());
        ResumenDia.FilaCita cafe = r.getCitas().get(1);
        assertEquals("CAFE", cafe.getArea());
        assertNull(cafe.getServicio());
        assertEquals(4, cafe.getPersonas());
        assertEquals("pz-res-confirmada", cafe.getEstadoClase());
        assertEquals(HOY, r.getFecha());
    }
}
