package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.service.AsistenteException;
import PrivateZone.PrivateZone.service.ModeloIaClient;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// cliente de la API REST de Google Gemini (generateContent con function calling); trabaja con JsonNode para no perder campos
@Service
public class GeminiModeloIaClient implements ModeloIaClient {

    private static final Logger LOG = LoggerFactory.getLogger(GeminiModeloIaClient.class);

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final int TIMEOUT_POR_DEFECTO = 20;
    private static final int MAX_MOTIVO = 500;

    private final RestClient restClient;
    private final ObjectMapper mapper;
    private final String llave;
    private final String modelo;

    @Autowired
    public GeminiModeloIaClient(ObjectMapper mapper, @Value("${gemini.api-key:}") String llave,
            @Value("${gemini.model:gemini-flash-latest}") String modelo,
            @Value("${gemini.timeout-segundos:20}") int timeoutSegundos) {
        this(RestClient.builder().requestFactory(fabrica(timeoutSegundos)), mapper, llave, modelo);
    }

    // para las pruebas: permite enlazar un servidor simulado al constructor del cliente
    GeminiModeloIaClient(RestClient.Builder constructor, ObjectMapper mapper, String llave, String modelo) {
        this.restClient = constructor.build();
        this.mapper = mapper;
        this.llave = llave == null ? "" : llave.trim();
        this.modelo = modelo == null || modelo.isBlank() ? "gemini-flash-latest" : modelo.trim();
    }

    private static JdkClientHttpRequestFactory fabrica(int timeoutSegundos) {
        Duration timeout = Duration.ofSeconds(timeoutSegundos > 0 ? timeoutSegundos : TIMEOUT_POR_DEFECTO);
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        fabrica.setReadTimeout(timeout);
        return fabrica;
    }

    @Override
    public boolean estaConfigurado() {
        return !llave.isEmpty();
    }

    @Override
    public JsonNode generar(String instrucciones, List<JsonNode> contenidos, JsonNode herramientas) {
        if (!estaConfigurado()) {
            throw new AsistenteException("asistente.error.noConfigurado", 503);
        }
        ObjectNode cuerpo = mapper.createObjectNode();
        cuerpo.putObject("system_instruction").putArray("parts").addObject().put("text", instrucciones);
        ArrayNode turnos = cuerpo.putArray("contents");
        for (JsonNode c : contenidos) {
            turnos.add(c);
        }
        if (herramientas != null && !herramientas.isEmpty()) {
            cuerpo.putArray("tools").addObject().set("function_declarations", herramientas);
        }

        String respuesta;
        try {
            // la llave viaja solo en el encabezado, nunca en la URL
            respuesta = restClient.post()
                    .uri(BASE_URL + "{modelo}:generateContent", modelo)
                    .header("x-goog-api-key", llave)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(mapper.writeValueAsString(cuerpo))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            // solo el código HTTP: nunca la llave ni el cuerpo del pedido o de la respuesta
            int codigo = e.getStatusCode().value();
            String motivo = motivoDelError(e);
            if (motivo.isEmpty()) {
                LOG.warn("Gemini respondió con el código {}", codigo);
            } else {
                LOG.warn("Gemini respondió con el código {}: {}", codigo, motivo);
            }
            throw errorDeEstado(codigo);
        } catch (RestClientException e) {
            LOG.warn("No se pudo conectar con Gemini ({})", e.getClass().getSimpleName());
            throw new AsistenteException("asistente.error.tiempo", 503);
        }
        return turnoDelModelo(respuesta);
    }

    // error.status y error.message del cuerpo de error de Google, sin la llave y recortados; si algo falla devuelve vacío
    String motivoDelError(RestClientResponseException e) {
        try {
            JsonNode error = mapper.readTree(e.getResponseBodyAsString()).path("error");
            String estado = error.path("status").asString("");
            String mensaje = error.path("message").asString("");
            if (estado.isEmpty() && mensaje.isEmpty()) {
                return "";
            }
            String motivo = ("status=" + estado + ", message=" + mensaje).replaceAll("[\r\n]+", " ");
            if (!llave.isEmpty()) {
                motivo = motivo.replace(llave, "***");
            }
            return motivo.length() > MAX_MOTIVO ? motivo.substring(0, MAX_MOTIVO) : motivo;
        } catch (RuntimeException ex) {
            return "";
        }
    }

    private static AsistenteException errorDeEstado(int codigo) {
        if (codigo == 429) {
            return new AsistenteException("asistente.error.cuota", 503);
        }
        if (codigo == 401 || codigo == 403) {
            return new AsistenteException("asistente.error.noDisponible", 503);
        }
        if (codigo >= 500) {
            return new AsistenteException("asistente.error.ocupado", 503);
        }
        return new AsistenteException("asistente.error.generico", 502);
    }

    // devuelve candidates[0].content sin tocarlo; una respuesta vacía o bloqueada por seguridad es un error de negocio
    private JsonNode turnoDelModelo(String respuesta) {
        JsonNode raiz;
        try {
            raiz = mapper.readTree(respuesta == null ? "" : respuesta);
        } catch (JacksonException e) {
            LOG.warn("Gemini devolvió una respuesta que no es JSON");
            throw new AsistenteException("asistente.error.vacia", 502);
        }
        if (raiz.path("promptFeedback").hasNonNull("blockReason")) {
            throw new AsistenteException("asistente.error.bloqueada", 502);
        }
        JsonNode candidato = raiz.path("candidates").path(0);
        String finalizacion = candidato.path("finishReason").asString("");
        JsonNode contenido = candidato.path("content");
        if (!contenido.path("parts").isArray() || contenido.path("parts").isEmpty()) {
            boolean bloqueada = List.of("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION").contains(finalizacion);
            throw new AsistenteException(bloqueada ? "asistente.error.bloqueada" : "asistente.error.vacia", 502);
        }
        // los turnos del modelo se reenvían con el rol "model"; si faltara, se agrega sin tocar nada más
        if (contenido.isObject() && !contenido.hasNonNull("role")) {
            ((ObjectNode) contenido).put("role", "model");
        }
        return contenido;
    }
}
