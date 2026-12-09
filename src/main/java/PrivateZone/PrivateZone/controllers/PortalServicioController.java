package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.dto.ServicioForm;
import PrivateZone.PrivateZone.service.CategoriaService;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.MenuPortalService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// pestaña Salón de "Menú y servicios"; solo Admin y Supervisor (SecurityConfig, /portal/servicios/**)
@Controller
@RequestMapping("/portal/servicios")
public class PortalServicioController {

    private final CategoriaService categoriaService;
    private final MenuPortalService menuPortalService;

    public PortalServicioController(CategoriaService categoriaService, MenuPortalService menuPortalService) {
        this.categoriaService = categoriaService;
        this.menuPortalService = menuPortalService;
    }

    @InitBinder("form")
    public void camposFormulario(WebDataBinder binder) {
        binder.setAllowedFields("nombre", "descripcion", "categoriaId", "duracionMinutos", "precio");
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String categoriaId,
            @RequestParam(required = false) String disponible, Model model) {
        Long categoria = FiltrosPortal.aLong(categoriaId);
        Boolean estado = FiltrosPortal.aDisponible(disponible);
        model.addAttribute("categorias", categoriaService.getCategoriasPorArea("SALON"));
        model.addAttribute("servicios", menuPortalService.getServicios(categoria, estado));
        model.addAttribute("categoriaSel", categoria);
        model.addAttribute("disponibleSel", estado);
        return "portal/servicios";
    }

    @PostMapping("/precio")
    public String cambiarPrecio(@RequestParam(required = false) String id,
            @RequestParam(required = false) String precio,
            Authentication autenticacion, RedirectAttributes redirect) {
        try {
            menuPortalService.actualizarPrecioServicio(FiltrosPortal.aLong(id), FiltrosPortal.aEntero(precio), autenticacion);
            redirect.addFlashAttribute("mensajeOk", "portal.productos.ok.precio");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/servicios";
    }

    @PostMapping("/{id}/disponible")
    public String cambiarDisponible(@PathVariable String id, @RequestParam(required = false) String valor,
            Authentication autenticacion, RedirectAttributes redirect) {
        boolean disponible = "true".equals(valor);
        try {
            menuPortalService.cambiarDisponibleServicio(FiltrosPortal.aLong(id), disponible, autenticacion);
            redirect.addFlashAttribute("mensajeOk", disponible ? "menuPortal.ok.activado" : "menuPortal.ok.pausado");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/servicios";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        ServicioForm form = new ServicioForm();
        form.setDuracionMinutos(45);
        return formulario(model, form);
    }

    @PostMapping("/nuevo")
    public String crear(@ModelAttribute("form") ServicioForm form, BindingResult binding,
            @RequestParam(value = "imagen", required = false) MultipartFile imagen,
            Authentication autenticacion, Model model, RedirectAttributes redirect) {
        try {
            menuPortalService.crearServicio(form, imagen, autenticacion);
        } catch (ContenidoException e) {
            model.addAttribute("errores", e.getClaves());
            return formulario(model, form);
        }
        redirect.addFlashAttribute("mensajeOk", "menuPortal.ok.servicioCreado");
        return "redirect:/portal/servicios";
    }

    private String formulario(Model model, ServicioForm form) {
        model.addAttribute("form", form);
        model.addAttribute("categorias", categoriaService.getCategoriasPorArea("SALON"));
        model.addAttribute("almacenamientoConfigurado", menuPortalService.almacenamientoConfigurado());
        return "portal/servicio-form";
    }
}
