package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.service.RecuperacionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

// Recuperar contraseña (HU-30): pedir el enlace por correo y elegir una contraseña nueva
@Controller
@RequestMapping("/recuperar")
public class RecuperarController {

    private static final int LARGO_MINIMO = 8;
    private static final int LARGO_MAXIMO = 72;   // BCrypt solo usa los primeros 72 bytes

    private final RecuperacionService recuperacionService;

    public RecuperarController(RecuperacionService recuperacionService) {
        this.recuperacionService = recuperacionService;
    }

    // ---------- Paso 1: pedir el enlace ----------

    @GetMapping
    public String solicitar() {
        return "recuperar/solicitar";
    }

    @PostMapping
    public String enviar(@RequestParam("correo") String correo, Model model) {
        recuperacionService.solicitarRecuperacion(correo);
        // siempre el mismo mensaje: así no se revela qué correos existen
        model.addAttribute("enviado", true);
        return "recuperar/solicitar";
    }

    // ---------- Paso 2: elegir la contraseña nueva ----------

    @GetMapping("/restablecer")
    public String restablecer(@RequestParam(value = "token", required = false) String token, Model model) {
        if (!recuperacionService.tokenValido(token)) {
            model.addAttribute("tokenInvalido", true);
        }
        model.addAttribute("token", token);
        return "recuperar/restablecer";
    }

    @PostMapping("/restablecer")
    public String guardar(@RequestParam("token") String token,
            @RequestParam("password") String password,
            @RequestParam("confirmacion") String confirmacion,
            Model model) {
        model.addAttribute("token", token);
        if (!recuperacionService.tokenValido(token)) {
            model.addAttribute("tokenInvalido", true);
            return "recuperar/restablecer";
        }
        String error = validarPassword(password, confirmacion);
        if (error != null) {
            model.addAttribute("error", error);
            return "recuperar/restablecer";
        }
        if (!recuperacionService.restablecer(token, password)) {
            model.addAttribute("tokenInvalido", true);
            return "recuperar/restablecer";
        }
        return "redirect:/login?restablecido";
    }

    // devuelve la clave del mensaje de error, o null si la contraseña sirve
    private String validarPassword(String password, String confirmacion) {
        if (password == null || password.length() < LARGO_MINIMO || password.length() > LARGO_MAXIMO) {
            return "recuperar.error.largo";
        }
        boolean hayLetra = password.chars().anyMatch(Character::isLetter);
        boolean hayNumero = password.chars().anyMatch(Character::isDigit);
        if (!hayLetra || !hayNumero) {
            return "recuperar.error.formato";
        }
        if (!password.equals(confirmacion)) {
            return "recuperar.error.noCoincide";
        }
        return null;
    }
}
