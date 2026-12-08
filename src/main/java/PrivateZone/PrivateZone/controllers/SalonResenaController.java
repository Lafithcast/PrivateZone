package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.ResenaForm;
import PrivateZone.PrivateZone.dto.ResenaResumen;
import PrivateZone.PrivateZone.service.ResenaException;
import PrivateZone.PrivateZone.service.ResenaService;
import PrivateZone.PrivateZone.service.ServicioService;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/salon/servicios/{id}/resenas")
public class SalonResenaController {

    private final ServicioService servicioService;
    private final ResenaService resenaService;

    public SalonResenaController(ServicioService servicioService, ResenaService resenaService) {
        this.servicioService = servicioService;
        this.resenaService = resenaService;
    }

    @GetMapping
    public String ver(@PathVariable Long id, @ModelAttribute("resenaForm") ResenaForm form,
            Model model, RedirectAttributes redirect) {
        Optional<Servicio> servicio = servicioService.buscarPorId(id);
        if (servicio.isEmpty() || !servicio.get().isDisponible()) {
            return servicioNoExiste(redirect);
        }
        prepararVista(model, servicio.get());
        return "salon/resenas";
    }

    @PostMapping
    public String enviar(@PathVariable Long id, @ModelAttribute("resenaForm") ResenaForm form,
            BindingResult binding, RedirectAttributes redirect) {
        Optional<Servicio> servicio = servicioService.buscarPorId(id);
        if (servicio.isEmpty() || !servicio.get().isDisponible()) {
            return servicioNoExiste(redirect);
        }
        String destino = "redirect:/salon/servicios/" + id + "/resenas#formulario-resena";
        try {
            // con el campo señuelo lleno el service no guarda nada y aquí se responde igual que si hubiera salido bien
            resenaService.crear(id, form);
        } catch (ResenaException e) {
            // se vuelve al formulario con lo que la persona escribió y los errores
            redirect.addFlashAttribute("errores", e.getClaves());
            redirect.addFlashAttribute("resenaForm", form);
            return destino;
        }
        redirect.addFlashAttribute("resenaOk", true);
        return destino;
    }

    private String servicioNoExiste(RedirectAttributes redirect) {
        redirect.addFlashAttribute("resenaError", "resenas.error.servicio");
        return "redirect:/salon";
    }

    private void prepararVista(Model model, Servicio servicio) {
        ResenaResumen resumen = resenaService.getResumenPorServicio().get(servicio.getId());
        model.addAttribute("servicio", servicio);
        model.addAttribute("resumen", resumen);
        model.addAttribute("resenas", resenaService.getAprobadas(servicio.getId()));
    }
}
