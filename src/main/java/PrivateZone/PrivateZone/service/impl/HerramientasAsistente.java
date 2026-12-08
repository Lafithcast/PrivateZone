package PrivateZone.PrivateZone.service.impl;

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
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// herramientas que el modelo puede pedir; delegan en los services existentes y validan todos los argumentos aquí, nunca se confía en el modelo
@Component
public class HerramientasAsistente {

    static final int MAX_CITAS_POR_SESION = 2;

    // mismas reglas del wizard de agendar
    private static final Pattern TELEFONO = Pattern.compile("[0-9 +\\-]+");
    private static final int MAX_NOMBRE = 80;
    private static final int MAX_TELEFONO = 20;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final Locale ES = Locale.forLanguageTag("es");

    private final ServicioService servicioService;
    private final PromocionService promocionService;
    private final ResenaService resenaService;
    private final CitaService citaService;
    private final MessageSource mensajes;
    private final ObjectMapper mapper;

    public HerramientasAsistente(ServicioService servicioService, PromocionService promocionService,
            ResenaService resenaService, CitaService citaService, MessageSource mensajes, ObjectMapper mapper) {
        this.servicioService = servicioService;
        this.promocionService = promocionService;
        this.resenaService = resenaService;
        this.citaService = citaService;
        this.mensajes = mensajes;
        this.mapper = mapper;
    }

    // definiciones (function_declarations) que se mandan al modelo
    public ArrayNode declaraciones() {
        ArrayNode lista = mapper.createArrayNode();

        ObjectNode servicios = lista.addObject();
        servicios.put("name", "listar_servicios");
        servicios.put("description", "Lista los servicios disponibles del Salón con id, nombre, categoría, precio en colones, "
                + "duración y calificación promedio de reseñas. Se puede filtrar por categoría.");
        ObjectNode propServicios = servicios.putObject("parameters").put("type", "object").putObject("properties");
        propServicios.putObject("categoria").put("type", "string")
                .put("description", "Nombre o parte del nombre de la categoría (opcional), por ejemplo Uñas.");

        ObjectNode promociones = lista.addObject();
        promociones.put("name", "listar_promociones_vigentes");
        promociones.put("description", "Lista las promociones vigentes hoy en Private Zone Wellness.");

        ObjectNode disponibilidad = lista.addObject();
        disponibilidad.put("name", "consultar_disponibilidad");
        disponibilidad.put("description", "Devuelve las horas libres de un servicio en una fecha, con las mismas reglas del agendado en línea.");
        ObjectNode parametrosDisp = disponibilidad.putObject("parameters").put("type", "object");
        ObjectNode propDisp = parametrosDisp.putObject("properties");
        propDisp.putObject("servicio_id").put("type", "integer").put("description", "Id del servicio, tomado de listar_servicios.");
        propDisp.putObject("fecha").put("type", "string").put("description", "Fecha en formato AAAA-MM-DD.");
        parametrosDisp.putArray("required").add("servicio_id").add("fecha");

        ObjectNode agendar = lista.addObject();
        agendar.put("name", "agendar_cita");
        agendar.put("description", "Agenda una cita en el Salón sin preferencia de especialista. Solo se llama cuando la persona "
                + "ya dio servicio, fecha, hora, nombre y teléfono y confirmó el resumen.");
        ObjectNode parametrosAgendar = agendar.putObject("parameters").put("type", "object");
        ObjectNode propAgendar = parametrosAgendar.putObject("properties");
        propAgendar.putObject("servicio_id").put("type", "integer").put("description", "Id del servicio.");
        propAgendar.putObject("nombre").put("type", "string").put("description", "Nombre completo de la persona.");
        propAgendar.putObject("telefono").put("type", "string").put("description", "Teléfono de contacto.");
        propAgendar.putObject("fecha").put("type", "string").put("description", "Fecha en formato AAAA-MM-DD.");
        propAgendar.putObject("hora").put("type", "string").put("description", "Hora de inicio en formato HH:mm (24 horas).");
        parametrosAgendar.putArray("required").add("servicio_id").add("nombre").add("telefono").add("fecha").add("hora");
        return lista;
    }

    // ejecuta la herramienta pedida y devuelve su resultado; un error se devuelve como {"error": "..."} para que el modelo se lo explique a la persona
    public JsonNode ejecutar(String nombre, JsonNode argumentos, HistorialAsistente historial) {
        JsonNode args = argumentos == null || argumentos.isNull() ? mapper.createObjectNode() : argumentos;
        if (nombre == null) {
            return error("asistente.tool.desconocida");
        }
        return switch (nombre) {
            case "listar_servicios" -> listarServicios(args);
            case "listar_promociones_vigentes" -> listarPromociones();
            case "consultar_disponibilidad" -> consultarDisponibilidad(args);
            case "agendar_cita" -> agendarCita(args, historial);
            default -> error("asistente.tool.desconocida");
        };
    }

    // ---------- listar_servicios ----------

    private JsonNode listarServicios(JsonNode args) {
        String filtro = normalizar(texto(args, "categoria"));
        Map<Long, ResenaResumen> resenas = resenaService.getResumenPorServicio();
        ArrayNode lista = mapper.createArrayNode();
        for (Servicio s : servicioService.getServiciosDisponibles()) {
            String categoria = s.getCategoria() == null ? "" : s.getCategoria().getNombre();
            if (!filtro.isEmpty() && !normalizar(categoria).contains(filtro)) {
                continue;
            }
            ObjectNode n = lista.addObject();
            n.put("id", s.getId());
            n.put("nombre", s.getNombre());
            n.put("categoria", categoria);
            n.put("precio_colones", s.getPrecio());
            n.put("duracion_minutos", s.getDuracionMinutos());
            ResenaResumen r = resenas.get(s.getId());
            if (r != null) {
                n.put("promedio_resenas", Math.round(r.getPromedio() * 10) / 10.0);
                n.put("cantidad_resenas", r.getCantidad());
            }
        }
        ObjectNode resultado = mapper.createObjectNode();
        resultado.set("servicios", lista);
        return resultado;
    }

    // ---------- listar_promociones_vigentes ----------

    private JsonNode listarPromociones() {
        ArrayNode lista = mapper.createArrayNode();
        for (Promocion p : promocionService.getPromocionesActivas()) {
            ObjectNode n = lista.addObject();
            n.put("titulo", p.getTitulo());
            n.put("etiqueta", p.getEtiqueta());
            if (p.getDescripcion() != null) {
                n.put("descripcion", p.getDescripcion());
            }
            n.put("precio_colones", p.getPrecio());
            if (p.getPrecioAnterior() != null) {
                n.put("precio_anterior_colones", p.getPrecioAnterior());
            }
            if (p.getFechaFin() != null) {
                n.put("vigente_hasta", p.getFechaFin().toString());
            }
        }
        ObjectNode resultado = mapper.createObjectNode();
        resultado.set("promociones", lista);
        return resultado;
    }

    // ---------- consultar_disponibilidad ----------

    private JsonNode consultarDisponibilidad(JsonNode args) {
        Servicio servicio = buscarServicio(args);
        if (servicio == null) {
            return error("agenda.error.servicio");
        }
        LocalDate fecha = fecha(args);
        if (fecha == null) {
            return error("asistente.tool.fechaInvalida");
        }
        String errorFecha = validarFecha(fecha);
        if (errorFecha != null) {
            return error(errorFecha);
        }
        ObjectNode resultado = mapper.createObjectNode();
        resultado.put("servicio", servicio.getNombre());
        resultado.put("fecha", fecha.toString());
        ArrayNode horas = resultado.putArray("horas_libres");
        for (LocalTime h : citaService.getHorasLibres(servicio, fecha)) {
            horas.add(h.format(HORA));
        }
        return resultado;
    }

    // ---------- agendar_cita ----------

    private JsonNode agendarCita(JsonNode args, HistorialAsistente historial) {
        if (historial.getCitas() >= MAX_CITAS_POR_SESION) {
            return error("asistente.tool.limiteCitas");
        }
        Servicio servicio = buscarServicio(args);
        if (servicio == null) {
            return error("agenda.error.servicio");
        }
        String nombre = texto(args, "nombre").trim();
        if (nombre.isEmpty() || nombre.length() > MAX_NOMBRE) {
            return error("agenda.error.nombre");
        }
        String telefono = texto(args, "telefono").trim();
        if (telefono.isEmpty() || telefono.length() > MAX_TELEFONO || !TELEFONO.matcher(telefono).matches()) {
            return error("agenda.error.telefono");
        }
        LocalDate fecha = fecha(args);
        if (fecha == null) {
            return error("asistente.tool.fechaInvalida");
        }
        String errorFecha = validarFecha(fecha);
        if (errorFecha != null) {
            return error(errorFecha);
        }
        LocalTime hora = hora(args);
        if (hora == null) {
            return error("asistente.tool.horaInvalida");
        }
        if (!citaService.getHorasInicio(servicio).contains(hora)) {
            return error("agenda.error.hora");
        }

        Cita cita = new Cita();
        cita.setServicio(servicio);
        // sin preferencia: el service asigna la primera especialista libre
        cita.setEspecialista(null);
        cita.setNombre(nombre);
        cita.setTelefono(telefono);
        cita.setFecha(fecha);
        cita.setHora(hora);
        try {
            Cita guardada = citaService.agendar(cita);
            historial.setCitas(historial.getCitas() + 1);
            ObjectNode resultado = mapper.createObjectNode();
            resultado.put("agendada", true);
            resultado.put("servicio", servicio.getNombre());
            resultado.put("fecha", guardada.getFecha().toString());
            resultado.put("hora", guardada.getHora().format(HORA));
            resultado.put("nombre", guardada.getNombre());
            resultado.put("telefono", guardada.getTelefono());
            resultado.put("precio_colones", servicio.getPrecio());
            resultado.put("estado", guardada.getEstado());
            return resultado;
        } catch (AgendaException e) {
            return error(e.getClave());
        }
    }

    // ---------- apoyo ----------

    // mismas reglas de fecha del wizard: no pasada y día de atención
    private String validarFecha(LocalDate fecha) {
        if (fecha.isBefore(LocalDate.now())) {
            return "agenda.error.fechaPasada";
        }
        if (!citaService.esDiaLaboral(fecha)) {
            return "agenda.error.diaNoLaboral";
        }
        return null;
    }

    private Servicio buscarServicio(JsonNode args) {
        Long id = entero(args, "servicio_id");
        if (id == null) {
            return null;
        }
        Optional<Servicio> servicio = servicioService.buscarPorId(id);
        return servicio.isPresent() && servicio.get().isDisponible() ? servicio.get() : null;
    }

    private ObjectNode error(String clave) {
        ObjectNode n = mapper.createObjectNode();
        n.put("error", mensajes.getMessage(clave, null, clave, ES));
        return n;
    }

    private static String texto(JsonNode args, String campo) {
        JsonNode n = args.path(campo);
        return n.isNull() || n.isMissingNode() ? "" : n.asString("");
    }

    // el modelo puede mandar el número como entero o como texto
    private static Long entero(JsonNode args, String campo) {
        JsonNode n = args.path(campo);
        if (n.isIntegralNumber()) {
            return n.asLong();
        }
        if (n.isString()) {
            try {
                return Long.parseLong(n.asString().trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static LocalDate fecha(JsonNode args) {
        try {
            return LocalDate.parse(texto(args, "fecha").trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static LocalTime hora(JsonNode args) {
        try {
            return LocalTime.parse(texto(args, "hora").trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    // minúsculas y sin tildes, para comparar categorías
    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(ES).trim();
    }
}
