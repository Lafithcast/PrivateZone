package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.service.AgendaPortalException;
import PrivateZone.PrivateZone.service.AgendaPortalService;
import java.time.LocalDate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/portal/agenda")
public class PortalAgendaController {

    private final AgendaPortalService agendaPortalService;

    public PortalAgendaController(AgendaPortalService agendaPortalService) {
        this.agendaPortalService = agendaPortalService;
    }

    @GetMapping
    public String ver(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long especialistaId,
            Authentication autenticacion, Model model) {
        // un filtro vacío del formulario equivale a no filtrar
        String estadoFiltro = estado == null || estado.isBlank() ? null : estado;
        model.addAttribute("agenda", agendaPortalService.getAgenda(fecha, estadoFiltro, especialistaId, autenticacion));
        return "portal/agenda";
    }

    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, @RequestParam(required = false) String estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            Authentication autenticacion, RedirectAttributes redirect) {
        try {
            agendaPortalService.cambiarEstado(id, estado, autenticacion);
            redirect.addFlashAttribute("mensajeOk", "agendaPortal.ok.estado");
        } catch (AgendaPortalException e) {
            redirect.addFlashAttribute("mensajeError", e.getClave());
        }
        if (fecha != null) {
            redirect.addAttribute("fecha", fecha.toString()); // ISO (yyyy-MM-dd), no el formato corto del idioma
        }
        return "redirect:/portal/agenda";
    }
}
