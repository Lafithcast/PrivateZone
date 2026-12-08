package PrivateZone.PrivateZone.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/portal")
public class PortalController {

    // a donde llega quien intenta abrir una pantalla que su rol no permite
    @GetMapping("/acceso-denegado")
    public String accesoDenegado() {
        return "portal/acceso-denegado";
    }
}
