package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Resena;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.ResenaForm;
import PrivateZone.PrivateZone.dto.ResenaResumen;
import PrivateZone.PrivateZone.dto.ResenasModeracion;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.ResenaPromedio;
import PrivateZone.PrivateZone.repository.ResenaRepository;
import PrivateZone.PrivateZone.repository.ServicioRepository;
import PrivateZone.PrivateZone.service.ResenaException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class ResenaServiceImplTest {

    private ResenaRepository resenaRepository;
    private ServicioRepository servicioRepository;
    private ColaboradorRepository colaboradorRepository;
    private ResenaServiceImpl service;
    private Servicio servicio;
    private Colaborador admin;
    private Authentication autenticacion;

    @BeforeEach
    void preparar() {
        resenaRepository = mock(ResenaRepository.class);
        servicioRepository = mock(ServicioRepository.class);
        colaboradorRepository = mock(ColaboradorRepository.class);
        service = new ResenaServiceImpl(resenaRepository, servicioRepository, colaboradorRepository);

        servicio = new Servicio();
        servicio.setId(1L);
        servicio.setNombre("Corte de cabello");
        servicio.setDisponible(true);
        when(servicioRepository.findById(1L)).thenReturn(Optional.of(servicio));
        when(resenaRepository.save(any(Resena.class))).thenAnswer(i -> i.getArgument(0));

        admin = new Colaborador();
        admin.setId(9L);
        admin.setNombre("Administrador");
        autenticacion = autenticacion("admin@privatezone.cr", "ROLE_ADMIN");
        when(colaboradorRepository.findByCorreo("admin@privatezone.cr")).thenReturn(Optional.of(admin));
    }

    private Authentication autenticacion(String correo, String rol) {
        return new UsernamePasswordAuthenticationToken(correo, "x", List.of(new SimpleGrantedAuthority(rol)));
    }

    private ResenaForm form(String nombre, Integer calificacion, String comentario) {
        ResenaForm f = new ResenaForm();
        f.setNombre(nombre);
        f.setCalificacion(calificacion);
        f.setComentario(comentario);
        return f;
    }

    private Resena resena(Long id, String estado) {
        Resena r = new Resena();
        r.setId(id);
        r.setServicio(servicio);
        r.setEstado(estado);
        return r;
    }

    private List<String> claves(ResenaForm f) {
        return assertThrows(ResenaException.class, () -> service.crear(1L, f)).getClaves();
    }

    @Test
    void crearQuedaPendienteYLimpiaEspacios() {
        Resena r = service.crear(1L, form("  Ana  ", 5, "  Excelente  ")).orElseThrow();
        assertEquals("PENDIENTE", r.getEstado());
        assertEquals("Ana", r.getNombre());
        assertEquals("Excelente", r.getComentario());
        assertEquals(5, r.getCalificacion());
        assertNotNull(r.getCreadaEn());
        assertEquals(null, r.getModeradaPor());
        verify(resenaRepository).save(r);
    }

    @Test
    void honeypotLlenoNoGuardaNada() {
        ResenaForm f = form("Bot", 5, "Compra ya");
        f.setWeb("http://spam");
        assertTrue(service.crear(1L, f).isEmpty());
        verify(resenaRepository, never()).save(any());
    }

    @Test
    void calificacionFueraDeRangoSeRechaza() {
        for (Integer mala : new Integer[] {null, 0, 6, -1}) {
            assertEquals(List.of("resenas.error.calificacion"), claves(form("Ana", mala, "Bien")));
        }
        verify(resenaRepository, never()).save(any());
    }

    @Test
    void limitesDeCalificacionSeAceptan() {
        assertEquals(1, service.crear(1L, form("Ana", 1, "Mala")).orElseThrow().getCalificacion());
        assertEquals(5, service.crear(1L, form("Ana", 5, "Buena")).orElseThrow().getCalificacion());
    }

    @Test
    void nombreYComentarioInvalidosSeRechazan() {
        assertEquals(List.of("resenas.error.nombre", "resenas.error.comentario"), claves(form("  ", 4, "")));
        assertEquals(List.of("resenas.error.nombre"), claves(form("x".repeat(81), 4, "Bien")));
        assertEquals(List.of("resenas.error.comentario"), claves(form("Ana", 4, "x".repeat(501))));
        // 500 caracteres exactos sí se aceptan
        assertTrue(service.crear(1L, form("Ana", 4, "x".repeat(500))).isPresent());
    }

    @Test
    void servicioInexistenteONoDisponible() {
        when(servicioRepository.findById(2L)).thenReturn(Optional.empty());
        assertEquals(List.of("resenas.error.servicio"),
                assertThrows(ResenaException.class, () -> service.crear(2L, form("Ana", 4, "Bien"))).getClaves());
        servicio.setDisponible(false);
        assertEquals(List.of("resenas.error.servicio"), claves(form("Ana", 4, "Bien")));
        verify(resenaRepository, never()).save(any());
    }

    @Test
    void promedioYConteoPorServicio() {
        ResenaPromedio a = mock(ResenaPromedio.class);
        when(a.getServicioId()).thenReturn(1L);
        when(a.getPromedio()).thenReturn(4.5);
        when(a.getCantidad()).thenReturn(2L);
        ResenaPromedio b = mock(ResenaPromedio.class);
        when(b.getServicioId()).thenReturn(7L);
        when(b.getPromedio()).thenReturn(3.0);
        when(b.getCantidad()).thenReturn(1L);
        when(resenaRepository.resumenAprobadas()).thenReturn(List.of(a, b));

        Map<Long, ResenaResumen> resumen = service.getResumenPorServicio();
        assertEquals(2, resumen.size());
        assertEquals(4.5, resumen.get(1L).getPromedio());
        assertEquals(2L, resumen.get(1L).getCantidad());
        assertEquals(3.0, resumen.get(7L).getPromedio());
        // un servicio sin reseñas aprobadas no aparece
        assertFalse(resumen.containsKey(5L));
    }

    @Test
    void transicionesValidasRegistranModerador() {
        String[][] casos = {{"PENDIENTE", "APROBADA"}, {"PENDIENTE", "RECHAZADA"}, {"APROBADA", "RECHAZADA"}};
        for (String[] caso : casos) {
            Resena r = resena(1L, caso[0]);
            when(resenaRepository.findById(1L)).thenReturn(Optional.of(r));
            Resena guardada = service.cambiarEstado(1L, caso[1], autenticacion);
            assertEquals(caso[1], guardada.getEstado());
            assertEquals(admin, guardada.getModeradaPor());
            assertNotNull(guardada.getModeradaEn());
        }
    }

    @Test
    void transicionesInvalidas() {
        String[][] casos = {{"APROBADA", "APROBADA"}, {"APROBADA", "PENDIENTE"}, {"RECHAZADA", "APROBADA"},
            {"RECHAZADA", "RECHAZADA"}, {"PENDIENTE", "PENDIENTE"}, {"PENDIENTE", "NADA"}};
        for (String[] caso : casos) {
            Resena r = resena(1L, caso[0]);
            when(resenaRepository.findById(1L)).thenReturn(Optional.of(r));
            assertEquals(List.of("resenasPortal.error.transicion"),
                    assertThrows(ResenaException.class, () -> service.cambiarEstado(1L, caso[1], autenticacion)).getClaves());
            assertEquals(caso[0], r.getEstado());
        }
        when(resenaRepository.findById(1L)).thenReturn(Optional.of(resena(1L, "PENDIENTE")));
        assertThrows(ResenaException.class, () -> service.cambiarEstado(1L, null, autenticacion));
        verify(resenaRepository, never()).save(any());
    }

    @Test
    void idInexistente() {
        when(resenaRepository.findById(99L)).thenReturn(Optional.empty());
        assertEquals(List.of("resenasPortal.error.noExiste"),
                assertThrows(ResenaException.class, () -> service.cambiarEstado(99L, "APROBADA", autenticacion)).getClaves());
    }

    @Test
    void sinColaboradorNoSeModera() {
        when(resenaRepository.findById(1L)).thenReturn(Optional.of(resena(1L, "PENDIENTE")));
        Authentication otra = autenticacion("nadie@privatezone.cr", "ROLE_ADMIN");
        when(colaboradorRepository.findByCorreo("nadie@privatezone.cr")).thenReturn(Optional.empty());
        assertEquals(List.of("resenasPortal.error.moderador"),
                assertThrows(ResenaException.class, () -> service.cambiarEstado(1L, "APROBADA", otra)).getClaves());
    }

    @Test
    void moderacionFiltraYCuenta() {
        when(resenaRepository.countByEstado("PENDIENTE")).thenReturn(2L);
        when(resenaRepository.countByEstado("APROBADA")).thenReturn(3L);
        when(resenaRepository.countByEstado("RECHAZADA")).thenReturn(1L);
        when(resenaRepository.findByEstadoOrderByCreadaEnDescIdDesc("PENDIENTE"))
                .thenReturn(List.of(resena(1L, "PENDIENTE")));
        when(resenaRepository.findByEstadoOrderByCreadaEnDescIdDesc("APROBADA"))
                .thenReturn(List.of(resena(2L, "APROBADA")));

        // sin filtro o con uno desconocido se muestran las pendientes
        for (String filtro : new String[] {null, "", "XYZ"}) {
            ResenasModeracion m = service.getModeracion(filtro);
            assertEquals("PENDIENTE", m.getFiltro());
            assertEquals(1, m.getResenas().size());
            assertEquals(List.of("APROBADA", "RECHAZADA"), m.getResenas().get(0).getAcciones());
        }
        ResenasModeracion m = service.getModeracion("APROBADA");
        assertEquals(6, m.getTotal());
        assertEquals(2, m.getPendientes());
        assertEquals(List.of("RECHAZADA"), m.getResenas().get(0).getAcciones());
        assertEquals("pz-res-confirmada", m.getResenas().get(0).getEstadoClase());
    }

    @Test
    void soloAdminSupervisorYRecepcionistaModeran() {
        assertTrue(service.puedeModerar(autenticacion("a", "ROLE_ADMIN")));
        assertTrue(service.puedeModerar(autenticacion("a", "ROLE_SUPERVISOR")));
        assertTrue(service.puedeModerar(autenticacion("a", "ROLE_RECEPCIONISTA")));
        assertFalse(service.puedeModerar(autenticacion("a", "ROLE_BARISTA")));
        assertFalse(service.puedeModerar(autenticacion("a", "ROLE_ESTILISTA")));
        assertFalse(service.puedeModerar(null));
    }
}
