package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.domain.Recomendacion;
import PrivateZone.PrivateZone.dto.BaristaRecomendacion;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.ProductoRepository;
import PrivateZone.PrivateZone.repository.RecomendacionRepository;
import PrivateZone.PrivateZone.service.CafeException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RecomendacionServiceImplTest {

    private RecomendacionRepository recomendaciones;
    private ColaboradorRepository colaboradores;
    private ProductoRepository productos;
    private RecomendacionServiceImpl servicio;
    private Colaborador sendry;
    private Colaborador hellen;
    private Producto capuchino;

    @BeforeEach
    void preparar() {
        recomendaciones = mock(RecomendacionRepository.class);
        colaboradores = mock(ColaboradorRepository.class);
        productos = mock(ProductoRepository.class);
        servicio = new RecomendacionServiceImpl(recomendaciones, colaboradores, productos);
        sendry = colaborador(1L, "CAFE", "ACTIVO");
        hellen = colaborador(2L, "CAFE", "ACTIVO");
        capuchino = new Producto();
        capuchino.setId(10L);
        capuchino.setNombre("Capuchino de la casa");
        capuchino.setDisponible(true);
    }

    private static Colaborador colaborador(Long id, String area, String estado) {
        Colaborador c = new Colaborador();
        c.setId(id);
        c.setArea(area);
        c.setEstado(estado);
        c.setNombre("Colaborador " + id);
        return c;
    }

    @Test
    void elEquipoMuestraSoloBaristasActivosConSuRecomendacion() {
        Colaborador inactivo = colaborador(3L, "CAFE", "INACTIVO");
        when(colaboradores.findByAreaOrderByIdAsc("CAFE")).thenReturn(List.of(sendry, hellen, inactivo));
        Recomendacion r = new Recomendacion();
        r.setColaboradorId(1L);
        r.setProducto(capuchino);
        when(recomendaciones.findByColaboradorIdIn(anyList())).thenReturn(List.of(r));

        List<BaristaRecomendacion> equipo = servicio.getEquipoCafe();

        assertEquals(2, equipo.size());
        assertEquals(capuchino, equipo.get(0).producto());
        assertTrue(equipo.get(0).isVisible());
        assertNull(equipo.get(1).producto());
        assertFalse(equipo.get(1).isVisible());
    }

    @Test
    void unProductoPausadoNoSeMuestraEnLaPaginaPublica() {
        capuchino.setDisponible(false);
        assertFalse(new BaristaRecomendacion(sendry, capuchino).isVisible());
    }

    @Test
    void guardaOReemplazaLaRecomendacion() {
        when(colaboradores.findById(1L)).thenReturn(Optional.of(sendry));
        when(productos.findById(10L)).thenReturn(Optional.of(capuchino));
        when(recomendaciones.findById(1L)).thenReturn(Optional.empty());

        servicio.guardar(1L, 10L);

        ArgumentCaptor<Recomendacion> captor = ArgumentCaptor.forClass(Recomendacion.class);
        verify(recomendaciones).save(captor.capture());
        assertEquals(1L, captor.getValue().getColaboradorId());
        assertEquals(capuchino, captor.getValue().getProducto());
    }

    @Test
    void sinProductoQuitaLaRecomendacion() {
        when(colaboradores.findById(1L)).thenReturn(Optional.of(sendry));
        servicio.guardar(1L, null);
        verify(recomendaciones).deleteById(1L);
        verify(recomendaciones, never()).save(any());
    }

    @Test
    void rechazaColaboradoresQueNoSonDelCafeYProductosInexistentes() {
        when(colaboradores.findById(5L)).thenReturn(Optional.of(colaborador(5L, "SALON", "ACTIVO")));
        CafeException salon = assertThrows(CafeException.class, () -> servicio.guardar(5L, 10L));
        assertEquals("recomendacion.error.barista", salon.getClaves().get(0));

        when(colaboradores.findById(1L)).thenReturn(Optional.of(sendry));
        when(productos.findById(999L)).thenReturn(Optional.empty());
        CafeException producto = assertThrows(CafeException.class, () -> servicio.guardar(1L, 999L));
        assertEquals("recomendacion.error.producto", producto.getClaves().get(0));
        verify(recomendaciones, never()).save(any());
    }
}
