package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.domain.Categoria;
import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Promocion;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.HistorialAsistente;
import PrivateZone.PrivateZone.dto.ResenaResumen;
import PrivateZone.PrivateZone.service.AgendaException;
import PrivateZone.PrivateZone.service.CitaService;
import PrivateZone.PrivateZone.service.PromocionService;
import PrivateZone.PrivateZone.service.ResenaService;
import PrivateZone.PrivateZone.service.ServicioService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.ResourceBundleMessageSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class HerramientasAsistenteTest {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private ServicioService servicioService;
    private PromocionService promocionService;
    private ResenaService resenaService;
    private CitaService citaService;
    private HerramientasAsistente herramientas;
    private Servicio manicura;
    private Servicio facial;
    private HistorialAsistente historial;
    private LocalDate manana;

    @BeforeEach
    void preparar() {
        servicioService = mock(ServicioService.class);
        promocionService = mock(PromocionService.class);
        resenaService = mock(ResenaService.class);
        citaService = mock(CitaService.class);
        // los mensajes reales, para comprobar también que las claves existen
        ResourceBundleMessageSource mensajes = new ResourceBundleMessageSource();
        mensajes.setBasename("messages");
        mensajes.setDefaultEncoding("UTF-8");
        mensajes.setFallbackToSystemLocale(false);
        herramientas = new HerramientasAsistente(servicioService, promocionService, resenaService, citaService, mensajes, mapper);
        historial = new HistorialAsistente();

        manicura = servicio(3L, "Manicura", "Uñas", 7000, 45, true);
        facial = servicio(9L, "Limpieza facial profunda", "Tratamientos Faciales", 18000, 60, true);
        when(servicioService.getServiciosDisponibles()).thenReturn(List.of(manicura, facial));
        when(servicioService.buscarPorId(3L)).thenReturn(Optional.of(manicura));
        when(servicioService.buscarPorId(9L)).thenReturn(Optional.of(facial));
        when(servicioService.buscarPorId(99L)).thenReturn(Optional.empty());

        manana = LocalDate.now().plusDays(1);
        if (manana.getDayOfWeek() == DayOfWeek.SUNDAY) {
            manana = manana.plusDays(1);
        }
        when(citaService.esDiaLaboral(any())).thenAnswer(i -> ((LocalDate) i.getArgument(0)).getDayOfWeek() != DayOfWeek.SUNDAY);
        when(citaService.getHorasInicio(any())).thenReturn(List.of(LocalTime.of(8, 0), LocalTime.of(8, 30), LocalTime.of(9, 0), LocalTime.of(10, 0)));
        when(citaService.agendar(any(Cita.class))).thenAnswer(i -> i.getArgument(0));
    }

    private Servicio servicio(Long id, String nombre, String categoria, int precio, int minutos, boolean disponible) {
        Servicio s = new Servicio(nombre, "d", minutos, precio, new Categoria("SALON", categoria, "d", 1, "bi-stars"));
        s.setId(id);
        s.setDisponible(disponible);
        return s;
    }

    private JsonNode args(String json) {
        return mapper.readTree(json);
    }

    private String error(JsonNode resultado) {
        return resultado.path("error").asString("");
    }

    private String argsAgendar(Long servicioId, String nombre, String telefono, String fecha, String hora) {
        return "{\"servicio_id\":" + servicioId + ",\"nombre\":\"" + nombre + "\",\"telefono\":\"" + telefono
                + "\",\"fecha\":\"" + fecha + "\",\"hora\":\"" + hora + "\"}";
    }

    @Test
    void declaraEnLasCuatroHerramientas() {
        List<String> nombres = herramientas.declaraciones().valueStream().map(n -> n.path("name").asString()).toList();
        assertEquals(List.of("listar_servicios", "listar_promociones_vigentes", "consultar_disponibilidad", "agendar_cita"), nombres);
    }

    @Test
    void herramientaDesconocidaDaError() {
        assertFalse(error(herramientas.ejecutar("borrar_todo", args("{}"), historial)).isEmpty());
        assertFalse(error(herramientas.ejecutar(null, null, historial)).isEmpty());
    }

    @Test
    void listarServiciosConYSinFiltro() {
        when(resenaService.getResumenPorServicio()).thenReturn(Map.of(3L, new ResenaResumen(4.5, 2)));

        JsonNode todos = herramientas.ejecutar("listar_servicios", args("{}"), historial);
        assertEquals(2, todos.path("servicios").size());
        JsonNode primero = todos.path("servicios").path(0);
        assertEquals(3, primero.path("id").asInt());
        assertEquals(7000, primero.path("precio_colones").asInt());
        assertEquals(45, primero.path("duracion_minutos").asInt());
        assertEquals(4.5, primero.path("promedio_resenas").asDouble());
        assertEquals(2, primero.path("cantidad_resenas").asInt());
        assertFalse(todos.path("servicios").path(1).has("promedio_resenas"));

        // el filtro no distingue mayúsculas ni tildes
        JsonNode unas = herramientas.ejecutar("listar_servicios", args("{\"categoria\":\"UNAS\"}"), historial);
        assertEquals(1, unas.path("servicios").size());
        assertEquals("Manicura", unas.path("servicios").path(0).path("nombre").asString());
        assertEquals(0, herramientas.ejecutar("listar_servicios", args("{\"categoria\":\"dentista\"}"), historial).path("servicios").size());
    }

    @Test
    void listarPromociones() {
        Promocion p = new Promocion("Café · Temporada", "Cold brew", "Frío", 2900, 3500, "bi-cup-straw", true, 1);
        p.setFechaFin(manana);
        when(promocionService.getPromocionesActivas()).thenReturn(List.of(p));
        JsonNode resultado = herramientas.ejecutar("listar_promociones_vigentes", null, historial);
        JsonNode n = resultado.path("promociones").path(0);
        assertEquals("Cold brew", n.path("titulo").asString());
        assertEquals(2900, n.path("precio_colones").asInt());
        assertEquals(3500, n.path("precio_anterior_colones").asInt());
        assertEquals(manana.toString(), n.path("vigente_hasta").asString());
    }

    @Test
    void disponibilidadValida() {
        when(citaService.getHorasLibres(manicura, manana)).thenReturn(List.of(LocalTime.of(9, 0), LocalTime.of(10, 30)));
        JsonNode r = herramientas.ejecutar("consultar_disponibilidad", args("{\"servicio_id\":3,\"fecha\":\"" + manana + "\"}"), historial);
        assertEquals(List.of("09:00", "10:30"), r.path("horas_libres").valueStream().map(JsonNode::asString).toList());
        // el id también puede llegar como texto
        r = herramientas.ejecutar("consultar_disponibilidad", args("{\"servicio_id\":\"3\",\"fecha\":\"" + manana + "\"}"), historial);
        assertEquals(2, r.path("horas_libres").size());
    }

    @Test
    void disponibilidadConArgumentosInvalidos() {
        // servicio inexistente, sin id, fecha mal escrita, fecha pasada y domingo
        assertTrue(error(herramientas.ejecutar("consultar_disponibilidad", args("{\"servicio_id\":99,\"fecha\":\"" + manana + "\"}"), historial)).length() > 5);
        assertTrue(error(herramientas.ejecutar("consultar_disponibilidad", args("{\"fecha\":\"" + manana + "\"}"), historial)).length() > 5);
        assertTrue(error(herramientas.ejecutar("consultar_disponibilidad", args("{\"servicio_id\":3,\"fecha\":\"mañana\"}"), historial)).contains("AAAA-MM-DD"));
        assertTrue(error(herramientas.ejecutar("consultar_disponibilidad",
                args("{\"servicio_id\":3,\"fecha\":\"" + LocalDate.now().minusDays(1) + "\"}"), historial)).contains("pasado"));
        LocalDate domingo = LocalDate.now().plusDays(1);
        while (domingo.getDayOfWeek() != DayOfWeek.SUNDAY) {
            domingo = domingo.plusDays(1);
        }
        assertTrue(error(herramientas.ejecutar("consultar_disponibilidad",
                args("{\"servicio_id\":3,\"fecha\":\"" + domingo + "\"}"), historial)).contains("lunes a s"));
        verify(citaService, never()).getHorasLibres(any(), any());
    }

    @Test
    void servicioNoDisponibleNoSeConsulta() {
        Servicio apagado = servicio(5L, "Apagado", "Uñas", 1000, 30, false);
        when(servicioService.buscarPorId(5L)).thenReturn(Optional.of(apagado));
        assertFalse(error(herramientas.ejecutar("consultar_disponibilidad", args("{\"servicio_id\":5,\"fecha\":\"" + manana + "\"}"), historial)).isEmpty());
    }

    @Test
    void agendarCitaValidaDelegaEnCitaService() {
        JsonNode r = herramientas.ejecutar("agendar_cita", args(argsAgendar(3L, "  Ana Mora  ", "8888-0000", manana.toString(), "09:00")), historial);

        assertTrue(r.path("agendada").asBoolean());
        assertEquals("Manicura", r.path("servicio").asString());
        assertEquals("09:00", r.path("hora").asString());
        ArgumentCaptor<Cita> captor = ArgumentCaptor.forClass(Cita.class);
        verify(citaService).agendar(captor.capture());
        Cita cita = captor.getValue();
        assertEquals("Ana Mora", cita.getNombre());
        assertEquals("8888-0000", cita.getTelefono());
        assertEquals(manana, cita.getFecha());
        assertEquals(LocalTime.of(9, 0), cita.getHora());
        assertEquals(manicura, cita.getServicio());
        // sin preferencia de especialista
        assertNull(cita.getEspecialista());
        assertEquals(1, historial.getCitas());
    }

    @Test
    void agendarCitaConArgumentosInvalidos() {
        String[] malos = {
            argsAgendar(99L, "Ana", "8888-0000", manana.toString(), "09:00"),
            argsAgendar(3L, "", "8888-0000", manana.toString(), "09:00"),
            argsAgendar(3L, "x".repeat(81), "8888-0000", manana.toString(), "09:00"),
            argsAgendar(3L, "Ana", "llamame ya", manana.toString(), "09:00"),
            argsAgendar(3L, "Ana", "1".repeat(21), manana.toString(), "09:00"),
            argsAgendar(3L, "Ana", "8888-0000", "mañana", "09:00"),
            argsAgendar(3L, "Ana", "8888-0000", LocalDate.now().minusDays(1).toString(), "09:00"),
            argsAgendar(3L, "Ana", "8888-0000", manana.toString(), "25:00"),
            argsAgendar(3L, "Ana", "8888-0000", manana.toString(), "23:00"),
            argsAgendar(3L, "Ana", "8888-0000", manana.toString(), "09:15")};
        for (String malo : malos) {
            JsonNode r = herramientas.ejecutar("agendar_cita", args(malo), historial);
            assertFalse(error(r).isEmpty(), malo);
            assertFalse(r.has("agendada"), malo);
        }
        verify(citaService, never()).agendar(any());
        assertEquals(0, historial.getCitas());
    }

    @Test
    void agendarCitaTraduceLaAgendaException() {
        when(citaService.agendar(any(Cita.class))).thenThrow(new AgendaException("agenda.error.sinEspecialistaLibre"));
        JsonNode r = herramientas.ejecutar("agendar_cita", args(argsAgendar(3L, "Ana", "8888-0000", manana.toString(), "09:00")), historial);
        assertTrue(error(r).contains("No hay especialistas disponibles"), error(r));
        assertEquals(0, historial.getCitas());
    }

    @Test
    void maximoDeCitasPorSesion() {
        String pedido = argsAgendar(3L, "Ana", "8888-0000", manana.toString(), "09:00");
        assertTrue(herramientas.ejecutar("agendar_cita", args(pedido), historial).path("agendada").asBoolean());
        assertTrue(herramientas.ejecutar("agendar_cita", args(pedido), historial).path("agendada").asBoolean());
        JsonNode tercera = herramientas.ejecutar("agendar_cita", args(pedido), historial);
        assertFalse(tercera.has("agendada"));
        assertTrue(error(tercera).contains("máximo"), error(tercera));
        verify(citaService, times(2)).agendar(any());
        assertEquals(2, historial.getCitas());
    }
}
