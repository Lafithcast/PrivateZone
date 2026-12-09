package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.PedidosPortalService;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// "Pedidos y reservas" del Café; el acceso por rol lo define SecurityConfig (/portal/pedidos/**)
@Controller
@RequestMapping("/portal/pedidos")
public class PortalPedidosController {

    private final PedidosPortalService pedidosPortalService;

    public PortalPedidosController(PedidosPortalService pedidosPortalService) {
        this.pedidosPortalService = pedidosPortalService;
    }

    // la fecha llega como texto: una fecha inválida muestra el día de hoy en vez de un error 400
    @GetMapping
    public String ver(@RequestParam(required = false) String fecha, Model model) {
        model.addAttribute("dia", pedidosPortalService.getDia(aFecha(fecha)));
        model.addAttribute("transiciones", PedidosPortalService.TRANSICIONES);
        return "portal/pedidos";
    }

    @PostMapping("/pedido/{id}/estado")
    public String estadoPedido(@PathVariable String id, @RequestParam(required = false) String estado,
            @RequestParam(required = false) String fecha, RedirectAttributes redirect) {
        try {
            pedidosPortalService.cambiarEstadoPedido(aLong(id), estado);
            redirect.addFlashAttribute("mensajeOk", "pedidosPortal.ok.pedido");
        } catch (CafeException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return volver(fecha, redirect);
    }

    @PostMapping("/reserva/{id}/estado")
    public String estadoReserva(@PathVariable String id, @RequestParam(required = false) String estado,
            @RequestParam(required = false) String fecha, RedirectAttributes redirect) {
        try {
            pedidosPortalService.cambiarEstadoReserva(aLong(id), estado);
            redirect.addFlashAttribute("mensajeOk", "pedidosPortal.ok.reserva");
        } catch (CafeException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return volver(fecha, redirect);
    }

    private static String volver(String fecha, RedirectAttributes redirect) {
        LocalDate dia = aFecha(fecha);
        if (dia != null) {
            redirect.addAttribute("fecha", dia.toString()); // ISO (yyyy-MM-dd), no el formato corto del idioma
        }
        return "redirect:/portal/pedidos";
    }

    private static LocalDate aFecha(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : LocalDate.parse(valor.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static Long aLong(String valor) {
        try {
            return valor == null ? null : Long.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
