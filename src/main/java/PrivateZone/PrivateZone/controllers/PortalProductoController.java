/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.dto.ProductoForm;
import PrivateZone.PrivateZone.security.Permisos;
import PrivateZone.PrivateZone.service.CategoriaService;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.MenuPortalService;
import PrivateZone.PrivateZone.service.ProductoService;
import PrivateZone.PrivateZone.service.RecomendacionService;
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

/**
 * Pestaña Café de "Menú y servicios" (HU-38–41).
 *
 * @author mafer
 */
@Controller
@RequestMapping("/portal/productos")
public class PortalProductoController {

    private final ProductoService productoService;
    private final CategoriaService categoriaService;
    private final RecomendacionService recomendacionService;
    private final MenuPortalService menuPortalService;

    public PortalProductoController(ProductoService productoService,
            CategoriaService categoriaService,
            RecomendacionService recomendacionService,
            MenuPortalService menuPortalService) {
        this.productoService = productoService;
        this.categoriaService = categoriaService;
        this.recomendacionService = recomendacionService;
        this.menuPortalService = menuPortalService;
    }

    @InitBinder("form")
    public void camposFormulario(WebDataBinder binder) {
        binder.setAllowedFields("nombre", "descripcion", "categoriaId", "precio", "paraLlevar", "disponible");
    }

    // los filtros llegan como texto: un valor raro equivale a no filtrar
    @GetMapping
    public String listar(@RequestParam(required = false) String categoriaId,
            @RequestParam(required = false) String disponible,
            Authentication autenticacion, Model model) {
        Long categoria = FiltrosPortal.aLong(categoriaId);
        Boolean estado = FiltrosPortal.aDisponible(disponible);
        model.addAttribute("categorias", categoriaService.getCategoriasPorArea("CAFE"));
        model.addAttribute("productos", menuPortalService.getProductos(categoria, estado));
        model.addAttribute("categoriaSel", categoria);
        model.addAttribute("disponibleSel", estado);
        // recomendaciones de baristas: solo administración y supervisión las ven y editan
        boolean editaRecomendaciones = Permisos.tieneAlgunRol(autenticacion, Permisos.rolesRecomendaciones());
        model.addAttribute("editaRecomendaciones", editaRecomendaciones);
        if (editaRecomendaciones) {
            model.addAttribute("equipoCafe", recomendacionService.getEquipoCafe());
            model.addAttribute("todosProductos", productoService.getProductos());
        }
        return "portal/productos";
    }

    // id y precio llegan como texto: un valor vacío o con letras se informa como error y no termina en 400/500
    @PostMapping("/precio")
    public String cambiarPrecio(@RequestParam(required = false) String id,
            @RequestParam(required = false) String precio,
            Authentication autenticacion, RedirectAttributes redirect) {
        try {
            menuPortalService.actualizarPrecioProducto(FiltrosPortal.aLong(id), FiltrosPortal.aEntero(precio), autenticacion);
            redirect.addFlashAttribute("mensajeOk", "portal.productos.ok.precio");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/productos";
    }

    @PostMapping("/{id}/disponible")
    public String cambiarDisponible(@PathVariable String id, @RequestParam(required = false) String valor,
            Authentication autenticacion, RedirectAttributes redirect) {
        boolean disponible = "true".equals(valor);
        try {
            menuPortalService.cambiarDisponibleProducto(FiltrosPortal.aLong(id), disponible, autenticacion);
            redirect.addFlashAttribute("mensajeOk", disponible ? "menuPortal.ok.activado" : "menuPortal.ok.pausado");
        } catch (ContenidoException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/productos";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        return formulario(model, new ProductoForm());
    }

    // un número que no se pudo convertir queda vacío y lo reporta el servicio
    @PostMapping("/nuevo")
    public String crear(@ModelAttribute("form") ProductoForm form, BindingResult binding,
            @RequestParam(value = "imagen", required = false) MultipartFile imagen,
            Authentication autenticacion, Model model, RedirectAttributes redirect) {
        try {
            menuPortalService.crearProducto(form, imagen, autenticacion);
        } catch (ContenidoException e) {
            model.addAttribute("errores", e.getClaves());
            return formulario(model, form);
        }
        redirect.addFlashAttribute("mensajeOk", "menuPortal.ok.productoCreado");
        return "redirect:/portal/productos";
    }

    private String formulario(Model model, ProductoForm form) {
        model.addAttribute("form", form);
        model.addAttribute("categorias", categoriaService.getCategoriasPorArea("CAFE"));
        model.addAttribute("almacenamientoConfigurado", menuPortalService.almacenamientoConfigurado());
        return "portal/producto-form";
    }
}
