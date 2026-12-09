package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.RecomendacionService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// producto que recomienda cada barista; SecurityConfig limita la ruta a administración y supervisión
@Controller
@RequestMapping("/portal/recomendaciones")
public class PortalRecomendacionController {

    private final RecomendacionService recomendacionService;

    public PortalRecomendacionController(RecomendacionService recomendacionService) {
        this.recomendacionService = recomendacionService;
    }

    @PostMapping("/{colaboradorId}")
    public String guardar(@PathVariable Long colaboradorId, @RequestParam(required = false) String productoId,
            RedirectAttributes redirect) {
        try {
            recomendacionService.guardar(colaboradorId, aLong(productoId));
            redirect.addFlashAttribute("mensajeOk", "recomendacion.ok");
        } catch (CafeException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/productos";
    }

    // "" (sin recomendación) o un valor no numérico se toman como "quitar la recomendación"
    private static Long aLong(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : Long.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
