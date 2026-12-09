/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.ReservaMesa;
import PrivateZone.PrivateZone.dto.PedidoForm;
import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.CategoriaService;
import PrivateZone.PrivateZone.service.HorarioCafe;
import PrivateZone.PrivateZone.service.PedidoService;
import PrivateZone.PrivateZone.service.RecomendacionService;
import PrivateZone.PrivateZone.service.ProductoService;
import PrivateZone.PrivateZone.service.ReservaMesaService;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 *
 * @author mafer
 */
@Controller
@RequestMapping("/cafe")
public class CafeController {

    private final CategoriaService categoriaService;
    private final ProductoService productoService;
    private final ReservaMesaService reservaMesaService;
    private final PedidoService pedidoService;
    private final RecomendacionService recomendacionService;

    public CafeController(CategoriaService categoriaService,
            ProductoService productoService,
            ReservaMesaService reservaMesaService,
            PedidoService pedidoService,
            RecomendacionService recomendacionService) {
        this.categoriaService = categoriaService;
        this.productoService = productoService;
        this.reservaMesaService = reservaMesaService;
        this.pedidoService = pedidoService;
        this.recomendacionService = recomendacionService;
    }

    // el formulario público solo puede llenar estos campos (nunca id ni estado)
    @InitBinder("reserva")
    public void camposReserva(WebDataBinder binder) {
        binder.setAllowedFields("nombre", "telefono", "fecha", "hora", "personas");
    }

    @InitBinder("pedidoForm")
    public void camposPedido(WebDataBinder binder) {
        binder.setAllowedFields("nombre", "telefono", "horaRetiro", "metodoPago", "cantidades*");
    }

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("categorias",
                categoriaService.getCategoriasPorArea("CAFE"));
        // equipo de baristas con el producto que recomienda cada uno (HU-17)
        model.addAttribute("equipo", recomendacionService.getEquipoCafe());
        return "cafe/inicio";
    }

    @GetMapping("/menu")
    public String menu(Model model) {
        model.addAttribute("categorias",
                categoriaService.getCategoriasPorArea("CAFE"));
        // el menú público solo muestra lo que hoy se puede pedir
        model.addAttribute("productos", productoService.getProductosDisponibles());
        return "cafe/menu";
    }

    @GetMapping("/reservar")
    public String reservar(Model model) {
        ReservaMesa reserva = new ReservaMesa();
        reserva.setPersonas(2);
        model.addAttribute("reserva", reserva);
        prepararReserva(model);
        return "cafe/reservar";
    }

    @PostMapping("/reservar")
    public String guardarReserva(@ModelAttribute("reserva") ReservaMesa reserva, BindingResult binding,
            Model model, RedirectAttributes redirect) {
        // un valor que no se pudo convertir (fecha u hora con otro formato) queda en null y lo reporta el servicio
        try {
            reservaMesaService.guardar(reserva);
        } catch (CafeException e) {
            model.addAttribute("errores", e.getClaves());
            prepararReserva(model);
            return "cafe/reservar";
        }
        redirect.addFlashAttribute("reservaOk", true);
        return "redirect:/cafe/reservar";
    }

    // ---------- Pedido para llevar (HU-19) ----------

    @GetMapping("/pedido")
    public String pedido(Model model) {
        PedidoForm form = new PedidoForm();
        form.setMetodoPago(Pedido.PAGO_CAJA);
        form.setHoraRetiro(pedidoService.getHoraMinimaRetiro());
        model.addAttribute("pedidoForm", form);
        prepararPedido(model);
        return "cafe/pedido";
    }

    @PostMapping("/pedido")
    public String guardarPedido(@ModelAttribute("pedidoForm") PedidoForm form, BindingResult binding,
            Model model, RedirectAttributes redirect) {
        // una cantidad u hora que no se pudo convertir queda vacía y la reporta el servicio
        try {
            Pedido pedido = pedidoService.crear(form);
            redirect.addFlashAttribute("pedidoListo", pedido);
            return "redirect:/cafe/pedido";
        } catch (CafeException e) {
            model.addAttribute("errores", e.getClaves());
            prepararPedido(model);
            return "cafe/pedido";
        }
    }

    private void prepararPedido(Model model) {
        model.addAttribute("categorias", categoriaService.getCategoriasPorArea("CAFE"));
        model.addAttribute("productos", pedidoService.getProductosParaLlevar());
        model.addAttribute("horaMinima", pedidoService.getHoraMinimaRetiro());
        model.addAttribute("horaCierre", HorarioCafe.CIERRE);
        model.addAttribute("recibePedidos", pedidoService.recibePedidosHoy());
        model.addAttribute("maxPorProducto", PedidoService.MAX_POR_PRODUCTO);
    }

    private void prepararReserva(Model model) {
        model.addAttribute("fechaMinima", LocalDate.now());
        model.addAttribute("horaApertura", HorarioCafe.APERTURA);
        model.addAttribute("horaCierre", HorarioCafe.CIERRE);
    }
}
