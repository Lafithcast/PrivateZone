package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.dto.AsistenteSolicitud;
import PrivateZone.PrivateZone.dto.HistorialAsistente;
import PrivateZone.PrivateZone.service.AsistenteException;
import PrivateZone.PrivateZone.service.AsistenteIaService;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

// chat del asistente virtual del Salón: recibe {"mensaje"} y responde {"respuesta"} o {"error"}
@Controller
@RequestMapping("/salon/asistente")
public class SalonAsistenteController {

    private static final String ATRIBUTO_HISTORIAL = "historialAsistente";

    private final AsistenteIaService asistenteService;
    private final MessageSource mensajes;

    public SalonAsistenteController(AsistenteIaService asistenteService, MessageSource mensajes) {
        this.asistenteService = asistenteService;
        this.mensajes = mensajes;
    }

    // el token CSRF se entrega por aquí y no dentro de la página: al final de una página larga la respuesta ya está enviada y no se puede crear la sesión
    @GetMapping(value = "/token", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, String>> token(CsrfToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("cabecera", token.getHeaderName(), "token", token.getToken()));
    }

    @PostMapping(value = "/mensaje", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, String>> mensaje(@RequestBody AsistenteSolicitud solicitud, HttpSession sesion,
            Locale idioma) {
        HistorialAsistente historial = historialDe(sesion);
        try {
            // un pedido a la vez por sesión: el historial no se comparte entre hilos
            String respuesta;
            synchronized (historial) {
                respuesta = asistenteService.conversar(historial, solicitud.getMensaje());
            }
            // se vuelve a guardar para que la sesión registre el cambio
            sesion.setAttribute(ATRIBUTO_HISTORIAL, historial);
            return ResponseEntity.ok(Map.of("respuesta", respuesta));
        } catch (AsistenteException e) {
            String texto = mensajes.getMessage(e.getClave(), null, e.getClave(), idioma);
            return ResponseEntity.status(e.getEstadoHttp()).body(Map.of("error", texto));
        }
    }

    private HistorialAsistente historialDe(HttpSession sesion) {
        synchronized (sesion) {
            Object actual = sesion.getAttribute(ATRIBUTO_HISTORIAL);
            if (actual instanceof HistorialAsistente h) {
                return h;
            }
            HistorialAsistente nuevo = new HistorialAsistente();
            sesion.setAttribute(ATRIBUTO_HISTORIAL, nuevo);
            return nuevo;
        }
    }
}
