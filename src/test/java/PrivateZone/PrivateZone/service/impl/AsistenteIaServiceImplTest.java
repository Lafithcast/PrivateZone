package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import PrivateZone.PrivateZone.dto.HistorialAsistente;
import PrivateZone.PrivateZone.service.AsistenteException;
import PrivateZone.PrivateZone.service.CitaService;
import PrivateZone.PrivateZone.service.ModeloIaClient;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AsistenteIaServiceImplTest {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private ModeloIaClient modelo;
    private HerramientasAsistente herramientas;
    private CitaService citaService;
    private LimitadorPedidos limitador;
    private AsistenteIaServiceImpl service;

    @BeforeEach
    void preparar() {
        modelo = mock(ModeloIaClient.class);
        herramientas = mock(HerramientasAsistente.class);
        citaService = mock(CitaService.class);
        limitador = new LimitadorPedidos(1000, 60_000, System::currentTimeMillis);
        service = new AsistenteIaServiceImpl(modelo, herramientas, citaService, limitador, mapper);

        when(modelo.estaConfigurado()).thenReturn(true);
        when(herramientas.declaraciones()).thenReturn(mapper.createArrayNode());
        when(citaService.getHoraApertura()).thenReturn(LocalTime.of(8, 0));
        when(citaService.getHoraCierre()).thenReturn(LocalTime.of(17, 0));
        when(citaService.esDiaLaboral(any())).thenAnswer(i -> ((java.time.LocalDate) i.getArgument(0)).getDayOfWeek() != DayOfWeek.SUNDAY);
    }

    private JsonNode json(String texto) {
        return mapper.readTree(texto);
    }

    private JsonNode turnoTexto(String texto) {
        return json("{\"role\":\"model\",\"parts\":[{\"text\":" + mapper.writeValueAsString(texto) + "}]}");
    }

    private JsonNode turnoFuncion(String nombre, String args) {
        return json("{\"role\":\"model\",\"parts\":[{\"functionCall\":{\"id\":\"c1\",\"name\":\"" + nombre + "\",\"args\":" + args
                + "},\"thoughtSignature\":\"FIRMA==\"}]}");
    }

    private String clave(Runnable accion) {
        return assertThrows(AsistenteException.class, accion::run).getClave();
    }

    @Test
    void bucleDeHerramientasHastaObtenerTexto() {
        JsonNode pideFuncion = turnoFuncion("listar_servicios", "{\"categoria\":\"uñas\"}");
        List<List<JsonNode>> vistos = new ArrayList<>();
        when(modelo.generar(anyString(), anyList(), any())).thenAnswer(i -> {
            vistos.add(new ArrayList<>(i.<List<JsonNode>>getArgument(1)));
            return vistos.size() == 1 ? pideFuncion : turnoTexto("Tenemos manicura y pedicura.");
        });
        when(herramientas.ejecutar(eq("listar_servicios"), any(), any())).thenReturn(json("{\"servicios\":[]}"));
        HistorialAsistente historial = new HistorialAsistente();

        String respuesta = service.conversar(historial, "  ¿Qué servicios de uñas hay?  ");

        assertEquals("Tenemos manicura y pedicura.", respuesta);
        verify(modelo, times(2)).generar(anyString(), anyList(), any());
        verify(herramientas).ejecutar(eq("listar_servicios"), eq(json("{\"categoria\":\"uñas\"}")), eq(historial));
        // primera llamada: solo el mensaje; segunda: mensaje, turno del modelo intacto y la respuesta de la función
        assertEquals(1, vistos.get(0).size());
        assertEquals("¿Qué servicios de uñas hay?", vistos.get(0).get(0).path("parts").path(0).path("text").asString());
        List<JsonNode> segunda = vistos.get(1);
        assertEquals(3, segunda.size());
        assertSame(pideFuncion, segunda.get(1));
        assertEquals("FIRMA==", segunda.get(1).path("parts").path(0).path("thoughtSignature").asString());
        JsonNode respuestaFuncion = segunda.get(2).path("parts").path(0).path("functionResponse");
        assertEquals("user", segunda.get(2).path("role").asString());
        assertEquals("listar_servicios", respuestaFuncion.path("name").asString());
        assertEquals("c1", respuestaFuncion.path("id").asString());
        assertTrue(respuestaFuncion.path("response").path("result").has("servicios"));
        // el historial guardado solo tiene textos
        assertEquals(2, historial.getTurnos().size());
        assertEquals("user", historial.getTurnos().get(0).getRol());
        assertEquals("model", historial.getTurnos().get(1).getRol());
        assertEquals(1, historial.getMensajes());
    }

    @Test
    void topeDeCincoIteraciones() {
        when(modelo.generar(anyString(), anyList(), any())).thenReturn(turnoFuncion("listar_servicios", "{}"));
        when(herramientas.ejecutar(anyString(), any(), any())).thenReturn(json("{}"));
        HistorialAsistente historial = new HistorialAsistente();

        assertEquals("asistente.error.iteraciones", clave(() -> service.conversar(historial, "hola")));

        verify(modelo, times(5)).generar(anyString(), anyList(), any());
        verify(herramientas, times(5)).ejecutar(anyString(), any(), any());
        assertTrue(historial.getTurnos().isEmpty());
    }

    @Test
    void respuestaSinTextoEsErrorDeNegocio() {
        when(modelo.generar(anyString(), anyList(), any())).thenReturn(turnoTexto("   "));
        assertEquals("asistente.error.vacia", clave(() -> service.conversar(new HistorialAsistente(), "hola")));
        // los fragmentos de razonamiento no cuentan como respuesta
        when(modelo.generar(anyString(), anyList(), any())).thenReturn(
                json("{\"role\":\"model\",\"parts\":[{\"text\":\"pensando\",\"thought\":true},{\"text\":\"Hola\"}]}"));
        assertEquals("Hola", service.conversar(new HistorialAsistente(), "hola"));
    }

    @Test
    void mensajeVacioOMuyLargo() {
        HistorialAsistente historial = new HistorialAsistente();
        assertEquals("asistente.error.mensajeVacio", clave(() -> service.conversar(historial, "   ")));
        assertEquals("asistente.error.mensajeVacio", clave(() -> service.conversar(historial, null)));
        AsistenteException largo = assertThrows(AsistenteException.class, () -> service.conversar(historial, "x".repeat(501)));
        assertEquals("asistente.error.mensajeLargo", largo.getClave());
        assertEquals(400, largo.getEstadoHttp());
        // 500 caracteres exactos sí se aceptan
        when(modelo.generar(anyString(), anyList(), any())).thenReturn(turnoTexto("ok"));
        assertEquals("ok", service.conversar(historial, "x".repeat(500)));
        assertEquals(1, historial.getMensajes());
    }

    @Test
    void topeDeMensajesPorSesion() {
        when(modelo.generar(anyString(), anyList(), any())).thenReturn(turnoTexto("ok"));
        HistorialAsistente historial = new HistorialAsistente();
        for (int i = 0; i < 30; i++) {
            service.conversar(historial, "mensaje " + i);
        }
        AsistenteException e = assertThrows(AsistenteException.class, () -> service.conversar(historial, "uno más"));
        assertEquals("asistente.error.limiteSesion", e.getClave());
        assertEquals(429, e.getEstadoHttp());
        verify(modelo, times(30)).generar(anyString(), anyList(), any());
    }

    @Test
    void historialSeRecortaADoceTurnosEmpezandoPorLaPersona() {
        when(modelo.generar(anyString(), anyList(), any())).thenReturn(turnoTexto("ok"));
        HistorialAsistente historial = new HistorialAsistente();
        for (int i = 0; i < 10; i++) {
            service.conversar(historial, "mensaje " + i);
        }
        assertEquals(12, historial.getTurnos().size());
        assertEquals("user", historial.getTurnos().get(0).getRol());
        assertEquals("mensaje 9", historial.getTurnos().get(10).getTexto());
    }

    @Test
    void limiteGlobalPorMinuto() {
        AtomicLong reloj = new AtomicLong(1_000);
        LimitadorPedidos diez = new LimitadorPedidos(10, 60_000, reloj::get);
        AsistenteIaServiceImpl limitado = new AsistenteIaServiceImpl(modelo, herramientas, citaService, diez, mapper);
        when(modelo.generar(anyString(), anyList(), any())).thenReturn(turnoTexto("ok"));
        for (int i = 0; i < 10; i++) {
            limitado.conversar(new HistorialAsistente(), "hola " + i);
        }
        HistorialAsistente otra = new HistorialAsistente();
        AsistenteException e = assertThrows(AsistenteException.class, () -> limitado.conversar(otra, "hola"));
        assertEquals("asistente.error.limiteGlobal", e.getClave());
        assertEquals(429, e.getEstadoHttp());
        // el mensaje rechazado no cuenta para la sesión
        assertEquals(0, otra.getMensajes());
        // pasado el minuto vuelve a funcionar
        reloj.addAndGet(60_001);
        assertEquals("ok", limitado.conversar(otra, "hola otra vez"));
    }

    @Test
    void sinLlaveSeLanzaLaExcepcionDeNegocio() {
        when(modelo.estaConfigurado()).thenReturn(false);
        assertFalse(service.estaDisponible());
        HistorialAsistente historial = new HistorialAsistente();
        AsistenteException e = assertThrows(AsistenteException.class, () -> service.conversar(historial, "hola"));
        assertEquals("asistente.error.noConfigurado", e.getClave());
        assertEquals(503, e.getEstadoHttp());
        verify(modelo, never()).generar(anyString(), anyList(), any());
        assertEquals(0, historial.getMensajes());
    }

    @Test
    void erroresDelModeloSePropaganSinGuardarElTurno() {
        when(modelo.generar(anyString(), anyList(), any())).thenThrow(new AsistenteException("asistente.error.cuota", 503));
        HistorialAsistente historial = new HistorialAsistente();
        assertEquals("asistente.error.cuota", clave(() -> service.conversar(historial, "hola")));
        assertTrue(historial.getTurnos().isEmpty());
        // el intento cuenta para el límite de la sesión
        assertEquals(1, historial.getMensajes());
    }

    @Test
    void lasInstruccionesIncluyenFechaHorarioYDiasDeAtencion() {
        String texto = service.instrucciones();
        assertTrue(texto.contains("America/Costa_Rica") || texto.contains("Costa Rica"));
        assertTrue(texto.contains("8:00") && texto.contains("17:00"), texto);
        assertTrue(texto.contains("excepto domingo"), texto);
        assertTrue(texto.contains("AAAA-MM-DD"));
        assertNotNull(texto);
    }
}
