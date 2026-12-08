package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.service.ResenaException;
import PrivateZone.PrivateZone.service.ResenaService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/portal/resenas")
public class PortalResenaController {

    private final ResenaService resenaService;

    public PortalResenaController(ResenaService resenaService) {
        this.resenaService = resenaService;
    }

    @GetMapping
    public String ver(@RequestParam(required = false) String estado, Authentication autenticacion, Model model) {
        exigirPermiso(autenticacion);
        model.addAttribute("moderacion", resenaService.getModeracion(estado));
        return "portal/resenas";
    }

    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, @RequestParam(required = false) String estado,
            @RequestParam(required = false) String filtro, Authentication autenticacion, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        try {
            resenaService.cambiarEstado(id, estado, autenticacion);
            redirect.addFlashAttribute("mensajeOk", "resenasPortal.ok.estado");
        } catch (ResenaException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        // se vuelve al mismo filtro
        if (filtro != null && !filtro.isBlank()) {
            redirect.addAttribute("estado", filtro);
        }
        return "redirect:/portal/resenas";
    }

    // la ruta no está en SecurityConfig, así que el rol se revisa aquí; AccessDeniedException lleva a la pantalla de acceso denegado
    private void exigirPermiso(Authentication autenticacion) {
        if (!resenaService.puedeModerar(autenticacion)) {
            throw new AccessDeniedException("Sin permiso para moderar reseñas");
        }
    }
}
