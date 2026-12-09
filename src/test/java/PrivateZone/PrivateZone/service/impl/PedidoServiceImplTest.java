package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.dto.PedidoForm;
import PrivateZone.PrivateZone.repository.PedidoRepository;
import PrivateZone.PrivateZone.repository.ProductoRepository;
import PrivateZone.PrivateZone.service.CafeException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PedidoServiceImplTest {

    private static final ZoneId ZONA = ZoneId.of("America/Costa_Rica");

    private PedidoRepository pedidos;
    private ProductoRepository productos;
    private Producto espresso;
    private Producto croissant;

    @BeforeEach
    void preparar() {
        pedidos = mock(PedidoRepository.class);
        productos = mock(ProductoRepository.class);
        when(pedidos.save(any())).thenAnswer(i -> i.getArgument(0));
        espresso = producto(1L, "Espresso doble", 1800);
        croissant = producto(2L, "Croissant de almendra", 2200);
        when(productos.findAllById(anyIterable())).thenReturn(List.of(espresso, croissant));
    }

    private static Producto producto(Long id, String nombre, int precio) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setPrecio(precio);
        p.setDisponible(true);
        p.setParaLlevar(true);
        return p;
    }

    // miércoles 9 de diciembre de 2026 a la hora indicada
    private PedidoServiceImpl servicioA(int hora, int minuto) {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 9, hora, minuto);
        return new PedidoServiceImpl(pedidos, productos, Clock.fixed(ahora.atZone(ZONA).toInstant(), ZONA));
    }

    private static PedidoForm valido() {
        PedidoForm f = new PedidoForm();
        f.setNombre(" Diego ");
        f.setTelefono("8723 4567");
        f.setHoraRetiro(LocalTime.of(10, 30));
        f.setMetodoPago("SINPE");
        f.getCantidades().put(1L, 2);
        f.getCantidades().put(2L, 1);
        f.getCantidades().put(3L, 0);
        return f;
    }

    private List<String> errores(PedidoServiceImpl servicio, PedidoForm form) {
        CafeException e = assertThrows(CafeException.class, () -> servicio.crear(form));
        verify(pedidos, never()).save(any());
        return e.getClaves();
    }

    @Test
    void creaElPedidoConTotalDelServidorYPreciosCopiados() {
        Pedido p = servicioA(10, 0).crear(valido());

        assertEquals(2 * 1800 + 2200, p.getTotal());
        assertEquals(2, p.getDetalles().size());
        assertEquals(1800, p.getDetalles().get(0).getPrecioUnitario());
        assertEquals("Diego", p.getNombre());
        assertEquals("8723-4567", p.getTelefono());
        assertEquals(LocalDate.of(2026, 12, 9), p.getFecha());
        assertEquals("PENDIENTE", p.getEstado());
        assertEquals(3, p.getCantidadArticulos());
    }

    @Test
    void exigeAlMenos15MinutosDePreparacion() {
        PedidoForm f = valido();
        f.setHoraRetiro(LocalTime.of(10, 10));
        assertTrue(errores(servicioA(10, 0), f).contains("pedido.error.horaMinima"));

        f.setHoraRetiro(LocalTime.of(10, 15));
        servicioA(10, 0).crear(f);
    }

    @Test
    void rechazaHorasFueraDeHorarioYDomingo() {
        PedidoForm f = valido();
        f.setHoraRetiro(LocalTime.of(17, 30));
        assertTrue(errores(servicioA(10, 0), f).contains("pedido.error.horario"));

        LocalDateTime domingo = LocalDateTime.of(2026, 12, 13, 10, 0);
        PedidoServiceImpl enDomingo = new PedidoServiceImpl(pedidos, productos,
                Clock.fixed(domingo.atZone(ZONA).toInstant(), ZONA));
        assertTrue(errores(enDomingo, valido()).contains("pedido.error.cerradoHoy"));
        assertFalse(enDomingo.recibePedidosHoy());
    }

    @Test
    void carritoVacioODatosFaltantes() {
        PedidoForm f = new PedidoForm();
        List<String> claves = errores(servicioA(10, 0), f);
        assertTrue(claves.containsAll(List.of("pedido.error.vacio", "pedido.error.nombre",
                "pedido.error.telefono", "pedido.error.hora", "pedido.error.pago")));
    }

    @Test
    void rechazaCantidadesFueraDeRangoYMetodoDePagoInventado() {
        PedidoForm f = valido();
        f.getCantidades().put(1L, 99);
        f.setMetodoPago("TARJETA");
        List<String> claves = errores(servicioA(10, 0), f);
        assertTrue(claves.contains("pedido.error.cantidad"));
        assertTrue(claves.contains("pedido.error.pago"));
    }

    @Test
    void rechazaProductosNoDisponiblesOQueNoExisten() {
        croissant.setDisponible(false);
        assertTrue(errores(servicioA(10, 0), valido()).contains("pedido.error.noDisponible"));

        PedidoForm inexistente = valido();
        inexistente.getCantidades().put(999L, 1);
        croissant.setDisponible(true);
        assertTrue(errores(servicioA(10, 0), inexistente).contains("pedido.error.noDisponible"));
    }

    @Test
    void horaMinimaSeRedondeaYRespetaLaApertura() {
        assertEquals(LocalTime.of(10, 20), servicioA(10, 2).getHoraMinimaRetiro());
        assertEquals(LocalTime.of(8, 0), servicioA(6, 30).getHoraMinimaRetiro());
        assertTrue(servicioA(16, 40).recibePedidosHoy());
        assertFalse(servicioA(16, 50).recibePedidosHoy());
    }
}
