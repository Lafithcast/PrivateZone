package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.service.CitaService;
import PrivateZone.PrivateZone.service.PayPalService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/paypal")
public class PayPalController {

    private static final Logger LOG = LoggerFactory.getLogger(PayPalController.class);

    private final PayPalService payPalService;
    private final CitaService citaService;

    public PayPalController(PayPalService payPalService, CitaService citaService) {
        this.payPalService = payPalService;
        this.citaService = citaService;
    }

    @PostMapping("/checkout")
    public String checkout(HttpSession session, RedirectAttributes ra) {
        try {
            Long citaId = (Long) session.getAttribute(PayPalService.CITA_POR_PAGAR);
            if (citaId == null) {
                throw new IllegalStateException("No hay una cita pendiente de pago en la sesión.");
            }
            Cita cita = citaService.buscarPorId(citaId).orElseThrow();
            return "redirect:" + payPalService.iniciarPago(cita);
        } catch (RuntimeException e) {
            LOG.warn("No se pudo iniciar el pago con PayPal: {}", e.getMessage());
            ra.addFlashAttribute("pagoError", "pago.error.iniciar");
            ra.addFlashAttribute("citaPorPagar", session.getAttribute(PayPalService.CITA_POR_PAGAR) != null);
            return "redirect:/salon";
        }
    }

    @GetMapping("/exito")
    public String exito(@RequestParam("token") String idOrden, HttpSession session, RedirectAttributes ra) {
        try {
            Long citaId = (Long) session.getAttribute(PayPalService.CITA_POR_PAGAR);
            payPalService.capturarPago(idOrden, citaId);
            ra.addFlashAttribute("pagoOk", true);
            return "redirect:/salon";
        } catch (RuntimeException e) {
            LOG.warn("No se pudo confirmar el pago con PayPal: {}", e.getMessage());
            ra.addFlashAttribute("pagoError", "pago.error.confirmar");
            return "redirect:/salon";
        }
    }

    @GetMapping("/cancelado")
    public String cancelado(HttpSession session, RedirectAttributes ra) {
        ra.addFlashAttribute("pagoError", "pago.cancelado");
        ra.addFlashAttribute("citaPorPagar", session.getAttribute(PayPalService.CITA_POR_PAGAR) != null);
        return "redirect:/salon";
    }
}
