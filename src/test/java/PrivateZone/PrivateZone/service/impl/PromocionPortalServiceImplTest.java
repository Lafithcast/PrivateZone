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

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Promocion;
import PrivateZone.PrivateZone.dto.PromocionForm;
import PrivateZone.PrivateZone.dto.PromocionesPortal;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.PromocionRepository;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.ImagenException;
import PrivateZone.PrivateZone.service.ImagenStorageService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class PromocionPortalServiceImplTest {

    private PromocionRepository promocionRepository;
    private ColaboradorRepository colaboradorRepository;
    private ImagenStorageService storage;
    private PromocionPortalServiceImpl service;
    private Colaborador admin;
    private Authentication autenticacion;

    @BeforeEach
    void preparar() {
        promocionRepository = mock(PromocionRepository.class);
        colaboradorRepository = mock(ColaboradorRepository.class);
        storage = mock(ImagenStorageService.class);
        service = new PromocionPortalServiceImpl(promocionRepository, colaboradorRepository, storage);

        admin = new Colaborador();
        admin.setId(1L);
        admin.setNombre("Administrador");
        autenticacion = autenticacion("admin@privatezone.cr", "ROLE_ADMIN");
        when(colaboradorRepository.findByCorreo("admin@privatezone.cr")).thenReturn(Optional.of(admin));
        when(promocionRepository.save(any(Promocion.class))).thenAnswer(i -> i.getArgument(0));
    }

    private Authentication autenticacion(String correo, String rol) {
        return new UsernamePasswordAuthenticationToken(correo, "x", List.of(new SimpleGrantedAuthority(rol)));
    }

    private PromocionForm form() {
        PromocionForm f = new PromocionForm();
        f.setEtiqueta("Café · Temporada");
        f.setTitulo("Cold brew");
        f.setDescripcion("Café frío");
        f.setPrecio(2900);
        f.setIcono("bi-cup-straw");
        return f;
    }

    private MockMultipartFile imagen() {
        return new MockMultipartFile("imagen", "x.jpg", "image/jpeg", new byte[] {1, 2, 3});
    }

    private Promocion promocion(Long id, boolean activa, LocalDate inicio, LocalDate fin) {
        Promocion p = new Promocion();
        p.setId(id);
        p.setTitulo("Promo " + id);
        p.setEtiqueta("E");
        p.setPrecio(1000);
        p.setActiva(activa);
        p.setFechaInicio(inicio);
        p.setFechaFin(fin);
        return p;
    }

    private List<String> claves(PromocionForm f) {
        return assertThrows(ContenidoException.class, () -> service.guardar(null, f, null, autenticacion)).getClaves();
    }

    @Test
    void crearConDatosValidosGuardaYAudita() {
        Promocion p = service.guardar(null, form(), null, autenticacion);
        assertEquals("Cold brew", p.getTitulo());
        assertEquals(admin, p.getActualizadoPor());
        assertNotNull(p.getActualizadoEn());
        assertEquals(null, p.getImagenUrl());
        verify(storage, never()).subir(any(), anyString());
    }

    @Test
    void tituloYEtiquetaObligatorios() {
        PromocionForm f = form();
        f.setTitulo("  ");
        f.setEtiqueta("");
        assertEquals(List.of("promoPortal.error.etiqueta", "promoPortal.error.titulo"), claves(f));
        verify(promocionRepository, never()).save(any());
    }

    @Test
    void precioMayorQueCero() {
        for (Integer malo : new Integer[] {null, 0, -5}) {
            PromocionForm f = form();
            f.setPrecio(malo);
            assertEquals(List.of("promoPortal.error.precio"), claves(f));
        }
    }

    @Test
    void precioAnteriorTieneQueSerMayorQueElPrecio() {
        PromocionForm f = form();
        f.setPrecioAnterior(2900);
        assertEquals(List.of("promoPortal.error.precioAnterior"), claves(f));
        f.setPrecioAnterior(2000);
        assertEquals(List.of("promoPortal.error.precioAnterior"), claves(f));
        f.setPrecioAnterior(3500);
        assertEquals(3500, service.guardar(null, f, null, autenticacion).getPrecioAnterior());
    }

    @Test
    void fechaFinNoPuedeSerAnteriorAlInicio() {
        PromocionForm f = form();
        f.setFechaInicio(LocalDate.of(2026, 10, 10));
        f.setFechaFin(LocalDate.of(2026, 10, 9));
        assertEquals(List.of("promoPortal.error.fechas"), claves(f));
        // el mismo día sí se permite
        f.setFechaFin(LocalDate.of(2026, 10, 10));
        assertEquals(f.getFechaInicio(), service.guardar(null, f, null, autenticacion).getFechaFin());
    }

    @Test
    void descripcionOrdenEIconoSeValidan() {
        PromocionForm f = form();
        f.setDescripcion("x".repeat(301));
        f.setOrden(-1);
        f.setIcono("bi-no-existe");
        assertEquals(List.of("promoPortal.error.descripcion", "promoPortal.error.icono", "promoPortal.error.orden"), claves(f));
    }

    @Test
    void elAreaSeGuardaYSoloAceptaCafeOSalon() {
        PromocionForm f = form();
        f.setArea("CAFE");
        assertEquals("CAFE", service.guardar(null, f, null, autenticacion).getArea());

        // sin elegir área queda en el valor por defecto del formulario
        assertEquals("SALON", service.guardar(null, form(), null, autenticacion).getArea());

        f.setArea("OTRA");
        assertEquals(List.of("promoPortal.error.area"), claves(f));
        f.setArea(null);
        assertEquals(List.of("promoPortal.error.area"), claves(f));
    }

    @Test
    void estadoCalculado() {
        LocalDate hoy = LocalDate.of(2026, 10, 3);
        assertEquals("VIGENTE", PromocionPortalServiceImpl.calcularEstado(promocion(1L, true, null, null), hoy));
        assertEquals("VIGENTE", PromocionPortalServiceImpl.calcularEstado(promocion(1L, true, hoy, hoy), hoy));
        assertEquals("PROGRAMADA", PromocionPortalServiceImpl.calcularEstado(promocion(1L, true, hoy.plusDays(1), null), hoy));
        assertEquals("VENCIDA", PromocionPortalServiceImpl.calcularEstado(promocion(1L, true, null, hoy.minusDays(1)), hoy));
        // una promoción apagada siempre es INACTIVA, aunque esté vencida
        assertEquals("INACTIVA", PromocionPortalServiceImpl.calcularEstado(promocion(1L, false, null, null), hoy));
        assertEquals("INACTIVA", PromocionPortalServiceImpl.calcularEstado(promocion(1L, false, null, hoy.minusDays(1)), hoy));
    }

    @Test
    void conteosYFiltroPorEstado() {
        LocalDate hoy = LocalDate.now();
        when(promocionRepository.findAll()).thenReturn(List.of(
                promocion(1L, true, null, null),
                promocion(2L, true, hoy.plusDays(3), null),
                promocion(3L, true, null, hoy.minusDays(2)),
                promocion(4L, false, null, null),
                promocion(5L, true, null, null)));
        PromocionesPortal todas = service.getPromociones(null);
        assertEquals("TODAS", todas.getFiltro());
        assertEquals(5, todas.getTotal());
        assertEquals(2, todas.getVigentes());
        assertEquals(1, todas.getProgramadas());
        assertEquals(1, todas.getVencidas());
        assertEquals(1, todas.getInactivas());
        assertEquals(5, todas.getPromociones().size());

        PromocionesPortal vigentes = service.getPromociones("VIGENTE");
        assertEquals(2, vigentes.getPromociones().size());
        // los conteos no dependen del filtro
        assertEquals(5, vigentes.getTotal());
        assertEquals(1, service.getPromociones("VENCIDA").getPromociones().size());
        assertEquals("TODAS", service.getPromociones("XYZ").getFiltro());
    }

    @Test
    void reemplazarLaImagenBorraLaAnterior() {
        Promocion existente = promocion(7L, true, null, null);
        existente.setImagenUrl("https://x/old.jpg");
        when(promocionRepository.findById(7L)).thenReturn(Optional.of(existente));
        when(storage.subir(any(), eq("promociones"))).thenReturn("https://x/new.jpg");

        Promocion p = service.guardar(7L, form(), imagen(), autenticacion);

        assertEquals("https://x/new.jpg", p.getImagenUrl());
        verify(storage).eliminar("https://x/old.jpg");
    }

    @Test
    void editarSinImagenNuevaConservaLaActual() {
        Promocion existente = promocion(7L, true, null, null);
        existente.setImagenUrl("https://x/old.jpg");
        when(promocionRepository.findById(7L)).thenReturn(Optional.of(existente));

        Promocion p = service.guardar(7L, form(), new MockMultipartFile("imagen", new byte[0]), autenticacion);

        assertEquals("https://x/old.jpg", p.getImagenUrl());
        verify(storage, never()).subir(any(), anyString());
        verify(storage, never()).eliminar(anyString());
    }

    @Test
    void siGuardarFallaSeBorraLaImagenNueva() {
        when(storage.subir(any(), eq("promociones"))).thenReturn("https://x/new.jpg");
        when(promocionRepository.save(any(Promocion.class))).thenThrow(new IllegalStateException("fallo"));
        assertThrows(IllegalStateException.class, () -> service.guardar(null, form(), imagen(), autenticacion));
        verify(storage).eliminar("https://x/new.jpg");
    }

    @Test
    void siElAlmacenamientoFallaNoSeGuardaNada() {
        when(storage.subir(any(), anyString())).thenThrow(new ImagenException("imagen.error.noConfigurado"));
        ContenidoException e = assertThrows(ContenidoException.class,
                () -> service.guardar(null, form(), imagen(), autenticacion));
        assertEquals(List.of("imagen.error.noConfigurado"), e.getClaves());
        verify(promocionRepository, never()).save(any());
    }

    @Test
    void eliminarBorraLaImagen() {
        Promocion existente = promocion(7L, true, null, null);
        existente.setImagenUrl("https://x/old.jpg");
        when(promocionRepository.findById(7L)).thenReturn(Optional.of(existente));
        service.eliminar(7L, autenticacion);
        verify(promocionRepository).delete(existente);
        verify(storage).eliminar("https://x/old.jpg");
    }

    @Test
    void idInexistente() {
        when(promocionRepository.findById(99L)).thenReturn(Optional.empty());
        assertEquals(List.of("promoPortal.error.noExiste"),
                assertThrows(ContenidoException.class, () -> service.guardar(99L, form(), null, autenticacion)).getClaves());
        assertEquals(List.of("promoPortal.error.noExiste"),
                assertThrows(ContenidoException.class, () -> service.eliminar(99L, autenticacion)).getClaves());
        assertEquals(List.of("promoPortal.error.noExiste"),
                assertThrows(ContenidoException.class, () -> service.cambiarActiva(99L, true, autenticacion)).getClaves());
        verify(promocionRepository, never()).delete(any(Promocion.class));
    }

    @Test
    void activarYDesactivarAudita() {
        Promocion existente = promocion(7L, true, null, null);
        when(promocionRepository.findById(7L)).thenReturn(Optional.of(existente));
        Promocion p = service.cambiarActiva(7L, false, autenticacion);
        assertFalse(p.isActiva());
        assertEquals(admin, p.getActualizadoPor());
        assertNotNull(p.getActualizadoEn());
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
