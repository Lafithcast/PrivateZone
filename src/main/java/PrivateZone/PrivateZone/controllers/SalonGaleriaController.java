package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.service.GaleriaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/salon/galeria")
public class SalonGaleriaController {

    private final GaleriaService galeriaService;

    public SalonGaleriaController(GaleriaService galeriaService) {
        this.galeriaService = galeriaService;
    }

    @GetMapping
    public String ver(@RequestParam(required = false) Long categoria, Model model) {
        model.addAttribute("categorias", galeriaService.getCategoriasSalon());
        model.addAttribute("categoriaActiva", categoria);
        model.addAttribute("imagenes", galeriaService.getActivas(categoria));
        return "salon/galeria";
    }
}
