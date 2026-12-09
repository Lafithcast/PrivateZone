package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.security.Permisos;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/portal")
public class PortalController {

    private static final String[] ROLES = {Permisos.ADMIN, Permisos.SUPERVISOR, Permisos.BARISTA,
        Permisos.ESTILISTA, Permisos.RECEPCIONISTA};

    // "/portal" lleva a la pantalla de inicio del rol de quien inició sesión
    @GetMapping
    public String inicio(Authentication autenticacion) {
        for (String rol : ROLES) {
            if (Permisos.tieneAlgunRol(autenticacion, rol)) {
                return "redirect:" + Permisos.inicio(rol);
            }
        }
        return "redirect:/portal/acceso-denegado";
    }

    // a donde llega quien intenta abrir una pantalla que su rol no permite (con cualquier método HTTP, también POST)
    @RequestMapping("/acceso-denegado")
    public String accesoDenegado() {
        return "portal/acceso-denegado";
    }
}
