package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.domain.Promocion;
import PrivateZone.PrivateZone.dto.PromocionForm;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.ImagenStorageService;
import PrivateZone.PrivateZone.service.PromocionPortalService;
import java.util.List;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// gestión de promociones del portal: lista, crear, editar, activar o desactivar y eliminar
@Controller
@RequestMapping("/portal/promociones")
public class PortalPromocionController {

    private static final String NO_EXISTE = "promoPortal.error.noExiste";

    private final PromocionPortalService promocionService;
    private final ImagenStorageService imagenStorage;

    public PortalPromocionController(PromocionPortalService promocionService, ImagenStorageService imagenStorage) {
        this.promocionService = promocionService;
        this.imagenStorage = imagenStorage;
    }

    // ---------- Lista ----------

    @GetMapping
    public String listar(@RequestParam(required = false) String estado, Authentication autenticacion, Model model) {
        exigirPermiso(autenticacion);
        model.addAttribute("portal", promocionService.getPromociones(estado));
        return "portal/promociones";
    }

    // ---------- Crear ----------

    @GetMapping("/nueva")
    public String nueva(Authentication autenticacion, Model model) {
        exigirPermiso(autenticacion);
        return formulario(model, null, new PromocionForm());
    }

    @PostMapping
    public String crear(@ModelAttribute("form") PromocionForm form, BindingResult binding,
            @RequestParam(value = "imagen", required = false) MultipartFile imagen,
            Authentication autenticacion, Model model, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        return guardar(null, form, binding, imagen, autenticacion, model, redirect);
    }

    // ---------- Editar ----------

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Authentication autenticacion, Model model, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        Optional<Promocion> promocion = promocionService.buscar(id);
        if (promocion.isEmpty()) {
            redirect.addFlashAttribute("mensajeError", NO_EXISTE);
            return "redirect:/portal/promociones";
        }
        Promocion p = promocion.get();
        PromocionForm form = new PromocionForm();
        form.setEtiqueta(p.getEtiqueta());
        form.setTitulo(p.getTitulo());
        form.setDescripcion(p.getDescripcion());
        form.setPrecio(p.getPrecio());
        form.setPrecioAnterior(p.getPrecioAnterior());
        form.setIcono(p.getIcono());
        form.setArea(p.getArea());
        form.setActiva(p.isActiva());
        form.setOrden(p.getOrden());
        form.setFechaInicio(p.getFechaInicio());
        form.setFechaFin(p.getFechaFin());
        return formulario(model, id, form);
    }

    @PostMapping("/{id}")
    public String actualizar(@PathVariable Long id, @ModelAttribute("form") PromocionForm form, BindingResult binding,
            @RequestParam(value = "imagen", required = false) MultipartFile imagen,
            Authentication autenticacion, Model model, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        return guardar(id, form, binding, imagen, autenticacion, model, redirect);
    }

    // ---------- Activar, desactivar y eliminar ----------

    @PostMapping("/{id}/activa")
    public String cambiarActiva(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean activa,
            Authentication autenticacion, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        try {
            promocionService.cambiarActiva(id, activa, autenticacion);
            redirect.addFlashAttribute("mensajeOk", activa ? "promoPortal.ok.activada" : "promoPortal.ok.desactivada");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/promociones";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, Authentication autenticacion, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        try {
            promocionService.eliminar(id, autenticacion);
            redirect.addFlashAttribute("mensajeOk", "promoPortal.ok.eliminada");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/promociones";
    }

    // ---------- Apoyo ----------

    private String guardar(Long id, PromocionForm form, BindingResult binding, MultipartFile imagen,
            Authentication autenticacion, Model model, RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            model.addAttribute("errores", List.of("promoPortal.error.datos"));
            return formulario(model, id, form);
        }
        try {
            promocionService.guardar(id, form, imagen, autenticacion);
        } catch (ContenidoException e) {
            if (e.getClaves().contains(NO_EXISTE)) {
                redirect.addFlashAttribute("mensajeError", NO_EXISTE);
                return "redirect:/portal/promociones";
            }
            // se vuelve al formulario con lo que la persona escribió
            model.addAttribute("errores", e.getClaves());
            return formulario(model, id, form);
        }
        redirect.addFlashAttribute("mensajeOk", "promoPortal.ok.guardada");
        return "redirect:/portal/promociones";
    }

    private String formulario(Model model, Long id, PromocionForm form) {
        // la imagen actual sale de la base de datos, no de lo que llegó en el formulario
        form.setImagenUrl(id == null ? null : promocionService.buscar(id).map(Promocion::getImagenUrl).orElse(null));
        model.addAttribute("form", form);
        model.addAttribute("id", id);
        model.addAttribute("edicion", id != null);
        model.addAttribute("iconos", promocionService.getIconos());
        model.addAttribute("almacenamientoConfigurado", imagenStorage.estaConfigurado());
        return "portal/promocion-form";
    }

    // la ruta no está en SecurityConfig para todos los roles, así que el rol se revisa aquí también
    private void exigirPermiso(Authentication autenticacion) {
        if (!promocionService.puedeGestionar(autenticacion)) {
            throw new AccessDeniedException("Sin permiso para gestionar promociones");
        }
    }
}
