/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.CategoriaService;
import PrivateZone.PrivateZone.service.ProductoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 *
 * @author mafer
 */
@Controller
@RequestMapping("/portal/productos")
public class PortalProductoController {

    private final ProductoService productoService;
    private final CategoriaService categoriaService;

    public PortalProductoController(ProductoService productoService,
            CategoriaService categoriaService) {
        this.productoService = productoService;
        this.categoriaService = categoriaService;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) Long categoriaId,
            Model model) {
        model.addAttribute("categorias",
                categoriaService.getCategoriasPorArea("CAFE"));
        model.addAttribute("productos", categoriaId == null
                ? productoService.getProductos()
                : productoService.getProductosPorCategoria(categoriaId));
        model.addAttribute("categoriaSel", categoriaId);
        return "portal/productos";
    }

    // id y precio llegan como texto: un valor vacío o con letras se informa como error y no termina en 400/500
    @PostMapping("/precio")
    public String cambiarPrecio(@RequestParam(required = false) String id,
            @RequestParam(required = false) String precio,
            RedirectAttributes redirect) {
        try {
            productoService.actualizarPrecio(aLong(id), aEntero(precio));
            redirect.addFlashAttribute("mensajeOk", "portal.productos.ok.precio");
        } catch (CafeException e) {
            redirect.addFlashAttribute("mensajeError", e.getClaves().get(0));
        }
        return "redirect:/portal/productos";
    }

    private static Long aLong(String valor) {
        try {
            return valor == null ? null : Long.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer aEntero(String valor) {
        try {
            return valor == null ? null : Integer.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}