package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Categoria;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.GaleriaImagen;
import PrivateZone.PrivateZone.dto.GaleriaForm;
import PrivateZone.PrivateZone.repository.CategoriaRepository;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.GaleriaImagenRepository;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.ImagenException;
import PrivateZone.PrivateZone.service.ImagenStorageService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class GaleriaServiceImplTest {

    private GaleriaImagenRepository galeriaRepository;
    private CategoriaRepository categoriaRepository;
    private ColaboradorRepository colaboradorRepository;
    private ImagenStorageService storage;
    private GaleriaServiceImpl service;
    private Colaborador admin;
    private Authentication autenticacion;
    private Categoria salon;
    private Categoria cafe;

    @BeforeEach
    void preparar() {
        galeriaRepository = mock(GaleriaImagenRepository.class);
        categoriaRepository = mock(CategoriaRepository.class);
        colaboradorRepository = mock(ColaboradorRepository.class);
        storage = mock(ImagenStorageService.class);
        service = new GaleriaServiceImpl(galeriaRepository, categoriaRepository, colaboradorRepository, storage);

        admin = new Colaborador();
        admin.setId(1L);
        autenticacion = autenticacion("admin@privatezone.cr", "ROLE_ADMIN");
        when(colaboradorRepository.findByCorreo("admin@privatezone.cr")).thenReturn(Optional.of(admin));
        when(galeriaRepository.save(any(GaleriaImagen.class))).thenAnswer(i -> i.getArgument(0));

        salon = new Categoria("SALON", "Uñas", "d", 7000, "bi-stars");
        salon.setId(6L);
        cafe = new Categoria("CAFE", "Repostería", "d", 2200, "bi-cake2");
        cafe.setId(3L);
        when(categoriaRepository.findById(6L)).thenReturn(Optional.of(salon));
        when(categoriaRepository.findById(3L)).thenReturn(Optional.of(cafe));
        when(categoriaRepository.findById(99L)).thenReturn(Optional.empty());
    }

    private Authentication autenticacion(String correo, String rol) {
        return new UsernamePasswordAuthenticationToken(correo, "x", List.of(new SimpleGrantedAuthority(rol)));
    }

    private GaleriaForm form() {
        GaleriaForm f = new GaleriaForm();
        f.setTitulo("Balayage");
        f.setDescripcion("Trabajo reciente");
        f.setCategoriaId(6L);
        return f;
    }

    private MockMultipartFile imagen() {
        return new MockMultipartFile("imagen", "x.jpg", "image/jpeg", new byte[] {1, 2, 3});
    }

    private GaleriaImagen imagenExistente(Long id) {
        GaleriaImagen g = new GaleriaImagen();
        g.setId(id);
        g.setTitulo("T");
        g.setImagenUrl("https://x/old.jpg");
        return g;
    }

    private List<String> claves(Long id, GaleriaForm f, MockMultipartFile img) {
        return assertThrows(ContenidoException.class, () -> service.guardar(id, f, img, autenticacion)).getClaves();
    }

    @Test
    void crearSinImagenFalla() {
        assertEquals(List.of("galeriaPortal.error.imagenObligatoria"), claves(null, form(), null));
        assertEquals(List.of("galeriaPortal.error.imagenObligatoria"),
                claves(null, form(), new MockMultipartFile("imagen", new byte[0])));
        verify(storage, never()).subir(any(), anyString());
        verify(galeriaRepository, never()).save(any());
    }

    @Test
    void crearConImagenGuardaYAudita() {
        when(storage.subir(any(), eq("galeria"))).thenReturn("https://x/new.jpg");
        GaleriaImagen g = service.guardar(null, form(), imagen(), autenticacion);
        assertEquals("https://x/new.jpg", g.getImagenUrl());
        assertEquals("Balayage", g.getTitulo());
        assertEquals(salon, g.getCategoria());
        assertEquals(admin, g.getActualizadoPor());
        assertNotNull(g.getCreadaEn());
        assertNotNull(g.getActualizadoEn());
    }

    @Test
    void validacionesDeTituloDescripcionYCategoria() {
        GaleriaForm f = form();
        f.setTitulo(" ");
        f.setDescripcion("x".repeat(201));
        f.setCategoriaId(3L);
        assertEquals(List.of("galeriaPortal.error.titulo", "galeriaPortal.error.descripcion", "galeriaPortal.error.categoria"),
                claves(null, f, imagen()));
        f = form();
        f.setTitulo("x".repeat(81));
        f.setCategoriaId(99L);
        assertEquals(List.of("galeriaPortal.error.titulo", "galeriaPortal.error.categoria"), claves(null, f, imagen()));
        // sin categoría se permite
        f = form();
        f.setCategoriaId(null);
        when(storage.subir(any(), anyString())).thenReturn("https://x/new.jpg");
        assertEquals(null, service.guardar(null, f, imagen(), autenticacion).getCategoria());
    }

    @Test
    void editarSinImagenNuevaConservaLaActual() {
        when(galeriaRepository.findById(5L)).thenReturn(Optional.of(imagenExistente(5L)));
        GaleriaImagen g = service.guardar(5L, form(), null, autenticacion);
        assertEquals("https://x/old.jpg", g.getImagenUrl());
        verify(storage, never()).subir(any(), anyString());
        verify(storage, never()).eliminar(anyString());
    }

    @Test
    void reemplazarLaImagenBorraLaAnterior() {
        when(galeriaRepository.findById(5L)).thenReturn(Optional.of(imagenExistente(5L)));
        when(storage.subir(any(), eq("galeria"))).thenReturn("https://x/new.jpg");
        GaleriaImagen g = service.guardar(5L, form(), imagen(), autenticacion);
        assertEquals("https://x/new.jpg", g.getImagenUrl());
        verify(storage).eliminar("https://x/old.jpg");
    }

    @Test
    void almacenamientoNoConfiguradoDaExcepcionDeNegocio() {
        when(storage.subir(any(), anyString())).thenThrow(new ImagenException("imagen.error.noConfigurado"));
        ContenidoException e = assertThrows(ContenidoException.class,
                () -> service.guardar(null, form(), imagen(), autenticacion));
        assertEquals(List.of("imagen.error.noConfigurado"), e.getClaves());
        verify(galeriaRepository, never()).save(any());
    }

    @Test
    void eliminarLlamaAlStorage() {
        GaleriaImagen g = imagenExistente(5L);
        when(galeriaRepository.findById(5L)).thenReturn(Optional.of(g));
        service.eliminar(5L, autenticacion);
        verify(galeriaRepository).delete(g);
        verify(storage).eliminar("https://x/old.jpg");
    }

    @Test
    void idInexistente() {
        when(galeriaRepository.findById(99L)).thenReturn(Optional.empty());
        assertEquals(List.of("galeriaPortal.error.noExiste"), claves(99L, form(), imagen()));
        assertEquals(List.of("galeriaPortal.error.noExiste"),
                assertThrows(ContenidoException.class, () -> service.eliminar(99L, autenticacion)).getClaves());
        assertEquals(List.of("galeriaPortal.error.noExiste"),
                assertThrows(ContenidoException.class, () -> service.cambiarActiva(99L, true, autenticacion)).getClaves());
        verify(storage, never()).eliminar(anyString());
    }

    @Test
    void filtroPorCategoria() {
        GaleriaImagen a = imagenExistente(1L);
        GaleriaImagen b = imagenExistente(2L);
        when(galeriaRepository.findByActivaTrueOrderByOrdenAscCreadaEnDescIdDesc()).thenReturn(List.of(a, b));
        when(galeriaRepository.findByActivaTrueAndCategoriaIdOrderByOrdenAscCreadaEnDescIdDesc(6L)).thenReturn(List.of(b));

        assertEquals(List.of(a, b), service.getActivas(null));
        assertEquals(List.of(b), service.getActivas(6L));
        verify(galeriaRepository).findByActivaTrueAndCategoriaIdOrderByOrdenAscCreadaEnDescIdDesc(6L);
    }

    @Test
    void activarYDesactivarAudita() {
        GaleriaImagen g = imagenExistente(5L);
        when(galeriaRepository.findById(5L)).thenReturn(Optional.of(g));
        GaleriaImagen resultado = service.cambiarActiva(5L, false, autenticacion);
        assertFalse(resultado.isActiva());
        assertEquals(admin, resultado.getActualizadoPor());
    }

    @Test
    void rolesQueGestionan() {
        assertTrue(service.puedeGestionar(autenticacion("a", "ROLE_ADMIN")));
        assertTrue(service.puedeGestionar(autenticacion("a", "ROLE_SUPERVISOR")));
        assertTrue(service.puedeGestionar(autenticacion("a", "ROLE_RECEPCIONISTA")));
        assertFalse(service.puedeGestionar(autenticacion("a", "ROLE_BARISTA")));
        assertFalse(service.puedeGestionar(autenticacion("a", "ROLE_ESTILISTA")));
        assertFalse(service.puedeGestionar(null));
    }
}
