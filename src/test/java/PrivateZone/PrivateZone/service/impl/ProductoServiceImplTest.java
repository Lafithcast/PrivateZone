package PrivateZone.PrivateZone.service.impl;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import PrivateZone.PrivateZone.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// el cambio de precio desde el portal se prueba en MenuPortalServiceImplTest
class ProductoServiceImplTest {

    private ProductoRepository repositorio;
    private ProductoServiceImpl servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(ProductoRepository.class);
        servicio = new ProductoServiceImpl(repositorio);
    }

    @Test
    void elMenuPublicoPideSoloDisponibles() {
        servicio.getProductosDisponibles();
        verify(repositorio).findByDisponibleTrueOrderByNombreAsc();
    }
}
