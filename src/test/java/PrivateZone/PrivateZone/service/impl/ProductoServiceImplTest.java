package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.repository.ProductoRepository;
import PrivateZone.PrivateZone.service.CafeException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProductoServiceImplTest {

    private ProductoRepository repositorio;
    private ProductoServiceImpl servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(ProductoRepository.class);
        servicio = new ProductoServiceImpl(repositorio);
    }

    @Test
    void actualizaUnPrecioValido() {
        Producto p = new Producto();
        p.setPrecio(1800);
        when(repositorio.findById(1L)).thenReturn(Optional.of(p));

        servicio.actualizarPrecio(1L, 2000);

        assertEquals(2000, p.getPrecio());
        verify(repositorio).save(p);
    }

    @Test
    void rechazaPreciosNegativosCeroOVacios() {
        for (Integer precio : new Integer[] {-500, 0, null, 1_000_001}) {
            CafeException e = assertThrows(CafeException.class, () -> servicio.actualizarPrecio(1L, precio));
            assertEquals("portal.productos.error.precio", e.getClaves().get(0));
        }
        verify(repositorio, never()).save(any());
    }

    @Test
    void unProductoQueNoExisteDaUnErrorControlado() {
        when(repositorio.findById(404L)).thenReturn(Optional.empty());

        CafeException e = assertThrows(CafeException.class, () -> servicio.actualizarPrecio(404L, 2000));
        assertEquals("portal.productos.error.noExiste", e.getClaves().get(0));

        CafeException sinId = assertThrows(CafeException.class, () -> servicio.actualizarPrecio(null, 2000));
        assertEquals("portal.productos.error.noExiste", sinId.getClaves().get(0));
        verify(repositorio, never()).save(any());
    }

    @Test
    void elMenuPublicoPideSoloDisponibles() {
        servicio.getProductosDisponibles();
        verify(repositorio).findByDisponibleTrueOrderByNombreAsc();
    }
}
