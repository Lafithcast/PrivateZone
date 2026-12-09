package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import PrivateZone.PrivateZone.service.AsistenteException;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class GeminiModeloIaClientTest {

    private static final String LLAVE = "AIzaSy_ejemplo_no_real";

    private final JsonMapper mapper = JsonMapper.builder().build();
    private MockRestServiceServer servidor;
    private GeminiModeloIaClient cliente;

    @BeforeEach
    void preparar() {
        RestClient.Builder constructor = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(constructor).build();
        cliente = new GeminiModeloIaClient(constructor, mapper, LLAVE, "gemini-flash-latest");
    }

    private List<JsonNode> contenidos() {
        return List.of(mapper.readTree("{\"role\":\"user\",\"parts\":[{\"text\":\"Hola\"}]}"));
    }

    private JsonNode herramientas() {
        return mapper.readTree("[{\"name\":\"listar_servicios\",\"description\":\"d\"}]");
    }

    private AsistenteException falla() {
        return assertThrows(AsistenteException.class, () -> cliente.generar("instrucciones", contenidos(), herramientas()));
    }

    @Test
    void laLlaveViajaEnElEncabezadoYNuncaEnLaUrl() {
        AtomicReference<String> uri = new AtomicReference<>();
        AtomicReference<HttpHeaders> encabezados = new AtomicReference<>();
        AtomicReference<String> cuerpo = new AtomicReference<>();
        servidor.expect(request -> {
            uri.set(request.getURI().toString());
            encabezados.set(request.getHeaders());
            cuerpo.set(((MockClientHttpRequest) request).getBodyAsString());
        }).andRespond(withSuccess("{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"Hola\"}]}}]}",
                MediaType.APPLICATION_JSON));

        cliente.generar("Sos el asistente", contenidos(), herramientas());

        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent", uri.get());
        assertFalse(uri.get().contains(LLAVE) || uri.get().contains("key="));
        assertEquals(LLAVE, encabezados.get().getFirst("x-goog-api-key"));
        // el cuerpo lleva las instrucciones, el historial y las herramientas, pero no la llave
        JsonNode enviado = mapper.readTree(cuerpo.get());
        assertEquals("Sos el asistente", enviado.path("system_instruction").path("parts").path(0).path("text").asString());
        assertEquals("user", enviado.path("contents").path(0).path("role").asString());
        assertEquals("listar_servicios", enviado.path("tools").path(0).path("function_declarations").path(0).path("name").asString());
        assertFalse(cuerpo.get().contains(LLAVE));
        servidor.verify();
    }

    @Test
    void elTurnoDelModeloLlegaIntactoConCamposDesconocidos() {
        String contenido = "{\"role\":\"model\",\"parts\":[{\"functionCall\":{\"id\":\"f1\",\"name\":\"consultar_disponibilidad\","
                + "\"args\":{\"servicio_id\":3,\"fecha\":\"2026-10-05\"}},\"thoughtSignature\":\"Cm8BAb+zAbc==\",\"campoNuevo\":{\"x\":[1,2]}}]}";
        servidor.expect(request -> { }).andRespond(withSuccess(
                "{\"candidates\":[{\"content\":" + contenido + ",\"finishReason\":\"STOP\"}],\"usageMetadata\":{\"totalTokenCount\":9}}",
                MediaType.APPLICATION_JSON));

        JsonNode turno = cliente.generar("i", contenidos(), herramientas());

        assertEquals(mapper.readTree(contenido), turno);
        assertEquals("Cm8BAb+zAbc==", turno.path("parts").path(0).path("thoughtSignature").asString());
        assertEquals("f1", turno.path("parts").path(0).path("functionCall").path("id").asString());
    }

    @Test
    void siFaltaElRolSeAgregaModel() {
        servidor.expect(request -> { }).andRespond(withSuccess(
                "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Hola\"}]}}]}", MediaType.APPLICATION_JSON));
        assertEquals("model", cliente.generar("i", contenidos(), herramientas()).path("role").asString());
    }

    @Test
    void cuotaAgotadaYErroresDelServidorSonErroresDeNegocioSinLaLlave() {
        servidor.expect(request -> { }).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .body("{\"error\":{\"message\":\"quota " + LLAVE + "\"}}").contentType(MediaType.APPLICATION_JSON));
        AsistenteException cuota = falla();
        assertEquals("asistente.error.cuota", cuota.getClave());
        assertEquals(503, cuota.getEstadoHttp());
        assertFalse(String.valueOf(cuota.getMessage()).contains(LLAVE));

        // un 500 se intenta 3 veces en total (la llamada y 2 reintentos)
        servidor.reset();
        servidor.expect(ExpectedCount.times(3), request -> { }).andRespond(withServerError());
        assertEquals("asistente.error.ocupado", falla().getClave());
        servidor.verify();

        servidor.reset();
        servidor.expect(request -> { }).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertEquals("asistente.error.noDisponible", falla().getClave());

        servidor.reset();
        servidor.expect(request -> { }).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertEquals("asistente.error.generico", falla().getClave());
    }

    // cliente con modelo principal, modelo de respaldo y espera 0 entre reintentos
    private void conRespaldo(String respaldo) {
        RestClient.Builder constructor = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(constructor).build();
        cliente = new GeminiModeloIaClient(constructor, mapper, LLAVE, "principal", respaldo, 0);
    }

    private static String urlDe(String modelo) {
        return "https://generativelanguage.googleapis.com/v1beta/models/" + modelo + ":generateContent";
    }

    private static final String RESPUESTA_OK = "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"Hola\"}]}}]}";

    @Test
    void un503SeReintentaYLuegoResponde() {
        conRespaldo("respaldo");
        servidor.expect(requestTo(urlDe("principal"))).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        servidor.expect(requestTo(urlDe("principal"))).andRespond(withSuccess(RESPUESTA_OK, MediaType.APPLICATION_JSON));

        JsonNode turno = cliente.generar("i", contenidos(), herramientas());

        assertEquals("Hola", turno.path("parts").path(0).path("text").asString());
        servidor.verify();
    }

    @Test
    void despuesDeTres503ResponderElRespaldo() {
        conRespaldo("respaldo");
        servidor.expect(ExpectedCount.times(3), requestTo(urlDe("principal"))).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        servidor.expect(requestTo(urlDe("respaldo"))).andRespond(withSuccess(RESPUESTA_OK, MediaType.APPLICATION_JSON));

        JsonNode turno = cliente.generar("i", contenidos(), herramientas());

        assertEquals("Hola", turno.path("parts").path(0).path("text").asString());
        servidor.verify();
    }

    @Test
    void un404EnElPrincipalUsaElRespaldoSinReintentar() {
        conRespaldo("respaldo");
        servidor.expect(requestTo(urlDe("principal"))).andRespond(withStatus(HttpStatus.NOT_FOUND));
        servidor.expect(requestTo(urlDe("respaldo"))).andRespond(withSuccess(RESPUESTA_OK, MediaType.APPLICATION_JSON));

        JsonNode turno = cliente.generar("i", contenidos(), herramientas());

        assertEquals("Hola", turno.path("parts").path(0).path("text").asString());
        servidor.verify();
    }

    @Test
    void siTodoFallaSeLanzaOcupado() {
        conRespaldo("respaldo");
        servidor.expect(ExpectedCount.times(3), requestTo(urlDe("principal"))).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        // el respaldo se llama una sola vez, sin reintentos
        servidor.expect(requestTo(urlDe("respaldo"))).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        AsistenteException e = falla();

        assertEquals("asistente.error.ocupado", e.getClave());
        servidor.verify();
    }

    @Test
    void un401NoReintentaNiUsaRespaldo() {
        conRespaldo("respaldo");
        servidor.expect(requestTo(urlDe("principal"))).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        AsistenteException e = falla();

        assertEquals("asistente.error.noDisponible", e.getClave());
        servidor.verify();
    }

    @Test
    void sinRespaldoOConElMismoModeloNoSeLlamaDeNuevo() {
        conRespaldo("");
        servidor.expect(requestTo(urlDe("principal"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertEquals("asistente.error.cuota", falla().getClave());
        servidor.verify();

        conRespaldo("principal");
        servidor.expect(requestTo(urlDe("principal"))).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertEquals("asistente.error.generico", falla().getClave());
        servidor.verify();
    }

    @Test
    void sinLlaveNoSeLlamaANadaAunqueHayaRespaldo() {
        RestClient.Builder constructor = RestClient.builder();
        MockRestServiceServer simulado = MockRestServiceServer.bindTo(constructor).build();
        GeminiModeloIaClient sinLlave = new GeminiModeloIaClient(constructor, mapper, "", "principal", "respaldo", 0);

        AsistenteException e = assertThrows(AsistenteException.class, () -> sinLlave.generar("i", contenidos(), herramientas()));

        assertEquals("asistente.error.noConfigurado", e.getClave());
        // no se esperaba ninguna llamada: si hubiera ocurrido alguna, la prueba habría fallado
        simulado.verify();
    }

    @Test
    void timeoutEsErrorDeNegocio() {
        servidor.expect(request -> { }).andRespond(withException(new SocketTimeoutException("lento")));
        assertEquals("asistente.error.tiempo", falla().getClave());
    }

    @Test
    void respuestasVaciasOBloqueadas() {
        servidor.expect(request -> { }).andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));
        assertEquals("asistente.error.vacia", falla().getClave());

        servidor.reset();
        servidor.expect(request -> { }).andRespond(withSuccess("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}", MediaType.APPLICATION_JSON));
        assertEquals("asistente.error.bloqueada", falla().getClave());

        servidor.reset();
        servidor.expect(request -> { }).andRespond(withSuccess(
                "{\"candidates\":[{\"finishReason\":\"SAFETY\",\"content\":{\"role\":\"model\"}}]}", MediaType.APPLICATION_JSON));
        assertEquals("asistente.error.bloqueada", falla().getClave());

        servidor.reset();
        servidor.expect(request -> { }).andRespond(withSuccess("esto no es json", MediaType.TEXT_PLAIN));
        assertEquals("asistente.error.vacia", falla().getClave());
    }

    @Test
    void sinLlaveNoSeLlamaAGemini() {
        GeminiModeloIaClient sinLlave = new GeminiModeloIaClient(RestClient.builder(), mapper, "  ", "gemini-flash-latest");
        assertFalse(sinLlave.estaConfigurado());
        AsistenteException e = assertThrows(AsistenteException.class, () -> sinLlave.generar("i", contenidos(), herramientas()));
        assertEquals("asistente.error.noConfigurado", e.getClave());
        assertTrue(cliente.estaConfigurado());
        servidor.verify();
    }

    @Test
    void conUn400SeRegistraElMotivoSinExponerLaLlave() {
        ch.qos.logback.classic.Logger log = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(GeminiModeloIaClient.class);
        ListAppender<ILoggingEvent> registros = new ListAppender<>();
        registros.start();
        log.addAppender(registros);
        try {
            // Google a veces repite en el mensaje el texto que no pudo interpretar, incluso la llave
            String cuerpoError = "{\"error\":{\"code\":400,\"status\":\"INVALID_ARGUMENT\","
                    + "\"message\":\"Invalid JSON payload received. Unknown name \\\"additionalProperties\\\" key=" + LLAVE + "\"}}";
            servidor.expect(request -> { }).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                    .body(cuerpoError).contentType(MediaType.APPLICATION_JSON));

            AsistenteException e = falla();

            // el usuario sigue viendo el mensaje genérico
            assertEquals("asistente.error.generico", e.getClave());
            assertEquals(502, e.getEstadoHttp());
            String linea = registros.list.stream().map(ILoggingEvent::getFormattedMessage)
                    .filter(m -> m.contains("400")).findFirst().orElseThrow();
            assertTrue(linea.contains("INVALID_ARGUMENT"), linea);
            assertTrue(linea.contains("Unknown name"), linea);
            assertFalse(linea.contains(LLAVE), linea);
            assertTrue(registros.list.stream().allMatch(ev -> ev.getLevel() == Level.WARN));
        } finally {
            log.detachAppender(registros);
        }
    }

    @Test
    void elMotivoSeRecortaYUnCuerpoRaroNoRompeNada() {
        org.springframework.web.client.RestClientResponseException largo = new org.springframework.web.client.RestClientResponseException(
                "x", 400, "Bad Request", null,
                ("{\"error\":{\"status\":\"INVALID_ARGUMENT\",\"message\":\"" + "a".repeat(2000) + "\"}}").getBytes(), null);
        assertEquals(500, cliente.motivoDelError(largo).length());

        for (String cuerpo : new String[] {"", "no es json", "{}", "[1,2]", "{\"error\":\"texto\"}"}) {
            org.springframework.web.client.RestClientResponseException raro = new org.springframework.web.client.RestClientResponseException(
                    "x", 400, "Bad Request", null, cuerpo.getBytes(), null);
            assertEquals("", cliente.motivoDelError(raro), cuerpo);
        }
    }
}
