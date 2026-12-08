package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.domain.GaleriaImagen;
import PrivateZone.PrivateZone.dto.GaleriaForm;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.GaleriaService;
import PrivateZone.PrivateZone.service.ImagenStorageService;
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

// administración de la galería del Salón: lista, crear, editar, activar o desactivar y eliminar
@Controller
@RequestMapping("/portal/galeria")
public class PortalGaleriaController {

    private static final String NO_EXISTE = "galeriaPortal.error.noExiste";

    private final GaleriaService galeriaService;
    private final ImagenStorageService imagenStorage;

    public PortalGaleriaController(GaleriaService galeriaService, ImagenStorageService imagenStorage) {
        this.galeriaService = galeriaService;
        this.imagenStorage = imagenStorage;
    }

    // ---------- Lista ----------

    @GetMapping
    public String listar(Authentication autenticacion, Model model) {
        exigirPermiso(autenticacion);
        model.addAttribute("imagenes", galeriaService.getTodas());
        return "portal/galeria";
    }

    // ---------- Crear ----------

    @GetMapping("/nueva")
    public String nueva(Authentication autenticacion, Model model) {
        exigirPermiso(autenticacion);
        return formulario(model, null, new GaleriaForm());
    }

    @PostMapping
    public String crear(@ModelAttribute("form") GaleriaForm form, BindingResult binding,
            @RequestParam(value = "imagen", required = false) MultipartFile imagen,
            Authentication autenticacion, Model model, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        return guardar(null, form, binding, imagen, autenticacion, model, redirect);
    }

    // ---------- Editar ----------

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Authentication autenticacion, Model model, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        Optional<GaleriaImagen> imagen = galeriaService.buscar(id);
        if (imagen.isEmpty()) {
            redirect.addFlashAttribute("mensajeError", NO_EXISTE);
            return "redirect:/portal/galeria";
        }
        GaleriaImagen g = imagen.get();
        GaleriaForm form = new GaleriaForm();
        form.setTitulo(g.getTitulo());
        form.setDescripcion(g.getDescripcion());
        form.setCategoriaId(g.getCategoria() == null ? null : g.getCategoria().getId());
        form.setActiva(g.isActiva());
        form.setOrden(g.getOrden());
        return formulario(model, id, form);
    }

    @PostMapping("/{id}")
    public String actualizar(@PathVariable Long id, @ModelAttribute("form") GaleriaForm form, BindingResult binding,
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
            galeriaService.cambiarActiva(id, activa, autenticacion);
            redirect.addFlashAttribute("mensajeOk", activa ? "galeriaPortal.ok.activada" : "galeriaPortal.ok.desactivada");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/galeria";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, Authentication autenticacion, RedirectAttributes redirect) {
        exigirPermiso(autenticacion);
        try {
            galeriaService.eliminar(id, autenticacion);
            redirect.addFlashAttribute("mensajeOk", "galeriaPortal.ok.eliminada");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/galeria";
    }

    // ---------- Apoyo ----------

    private String guardar(Long id, GaleriaForm form, BindingResult binding, MultipartFile imagen,
            Authentication autenticacion, Model model, RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            model.addAttribute("errores", List.of("galeriaPortal.error.datos"));
            return formulario(model, id, form);
        }
        try {
            galeriaService.guardar(id, form, imagen, autenticacion);
        } catch (ContenidoException e) {
            if (e.getClaves().contains(NO_EXISTE)) {
                redirect.addFlashAttribute("mensajeError", NO_EXISTE);
                return "redirect:/portal/galeria";
            }
            // se vuelve al formulario con lo que la persona escribió
            model.addAttribute("errores", e.getClaves());
            return formulario(model, id, form);
        }
        redirect.addFlashAttribute("mensajeOk", "galeriaPortal.ok.guardada");
        return "redirect:/portal/galeria";
    }

    private String formulario(Model model, Long id, GaleriaForm form) {
        // la imagen actual sale de la base de datos, no de lo que llegó en el formulario
        form.setImagenUrl(id == null ? null : galeriaService.buscar(id).map(GaleriaImagen::getImagenUrl).orElse(null));
        model.addAttribute("form", form);
        model.addAttribute("id", id);
        model.addAttribute("edicion", id != null);
        model.addAttribute("categorias", galeriaService.getCategoriasSalon());
        model.addAttribute("almacenamientoConfigurado", imagenStorage.estaConfigurado());
        return "portal/galeria-form";
    }

    // /portal/galeria no tiene regla propia en SecurityConfig, así que el rol se revisa aquí
    private void exigirPermiso(Authentication autenticacion) {
        if (!galeriaService.puedeGestionar(autenticacion)) {
            throw new AccessDeniedException("Sin permiso para gestionar la galería");
        }
    }
}
