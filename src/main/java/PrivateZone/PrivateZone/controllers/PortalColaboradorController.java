package PrivateZone.PrivateZone.controllers;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Rol;
import PrivateZone.PrivateZone.dto.ColaboradorForm;
import PrivateZone.PrivateZone.security.Permisos;
import PrivateZone.PrivateZone.service.ColaboradorService;
import PrivateZone.PrivateZone.service.RecuperacionService;
import PrivateZone.PrivateZone.service.RolService;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// Colaboradores y roles (HU-46): lista, crear, editar, activar / desactivar e invitar
@Controller
@RequestMapping("/portal/colaboradores")
public class PortalColaboradorController {

    private static final List<String> AREAS = List.of("CAFE", "SALON", "ADMIN");
    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final ColaboradorService colaboradorService;
    private final RolService rolService;
    private final RecuperacionService recuperacionService;

    public PortalColaboradorController(ColaboradorService colaboradorService, RolService rolService,
            RecuperacionService recuperacionService) {
        this.colaboradorService = colaboradorService;
        this.rolService = rolService;
        this.recuperacionService = recuperacionService;
    }

    // ---------- Lista ----------

    @GetMapping
    public String listar(Model model) {
        List<Colaborador> lista = colaboradorService.getColaboradores();

        // personas por rol, para las tarjetas de arriba
        Map<Long, Long> conteo = new HashMap<>();
        for (Colaborador c : lista) {
            if (c.getRol() != null) {
                conteo.merge(c.getRol().getId(), 1L, Long::sum);
            }
        }

        model.addAttribute("colaboradores", lista);
        model.addAttribute("roles", rolService.getRoles());
        model.addAttribute("conteoRoles", conteo);
        model.addAttribute("permisosPorRol", Permisos.mapaPorRol());
        model.addAttribute("todosPermisos", Arrays.stream(Permisos.Permiso.values()).map(Enum::name).toList());
        return "portal/colaboradores";
    }

    // ---------- Crear y editar ----------

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new ColaboradorForm());
        prepararForm(model, false);
        return "portal/colaborador-form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        Optional<Colaborador> encontrado = colaboradorService.buscarPorId(id);
        if (encontrado.isEmpty()) {
            redirect.addFlashAttribute("error", "portal.colaboradores.error.noExiste");
            return "redirect:/portal/colaboradores";
        }
        Colaborador c = encontrado.get();
        ColaboradorForm form = new ColaboradorForm();
        form.setId(c.getId());
        form.setNombre(c.getNombre());
        form.setCorreo(c.getCorreo());
        form.setArea(c.getArea());
        form.setPuesto(c.getPuesto());
        form.setRolId(c.getRol() != null ? c.getRol().getId() : null);
        form.setInvitar(false);
        model.addAttribute("form", form);
        prepararForm(model, true);
        return "portal/colaborador-form";
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("form") ColaboradorForm form, Model model, RedirectAttributes redirect) {
        boolean edicion = form.getId() != null;
        Colaborador existente = null;
        if (edicion) {
            existente = colaboradorService.buscarPorId(form.getId()).orElse(null);
            if (existente == null) {
                redirect.addFlashAttribute("error", "portal.colaboradores.error.noExiste");
                return "redirect:/portal/colaboradores";
            }
        }

        // se limpian los textos y se valida todo en el servidor
        form.setNombre(limpiar(form.getNombre()));
        form.setCorreo(limpiar(form.getCorreo()));
        form.setPuesto(limpiar(form.getPuesto()));
        Rol rol = form.getRolId() == null ? null : rolService.buscarPorId(form.getRolId()).orElse(null);

        List<String> errores = validar(form, rol, existente);
        if (!errores.isEmpty()) {
            model.addAttribute("errores", errores);
            prepararForm(model, edicion);
            return "portal/colaborador-form";
        }

        Colaborador c = edicion ? existente : new Colaborador();
        c.setNombre(form.getNombre());
        c.setCorreo(form.getCorreo().isEmpty() ? null : form.getCorreo());
        c.setArea(form.getArea());
        c.setPuesto(form.getPuesto());
        c.setRol(rol);
        c.setIniciales(iniciales(form.getNombre()));
        if (!edicion) {
            c.setEstado("ACTIVO");
        }
        c = colaboradorService.guardar(c);

        // un colaborador nuevo con correo recibe el enlace para elegir su contraseña
        if (!edicion && form.isInvitar() && c.getCorreo() != null) {
            recuperacionService.enviarInvitacion(c);
            redirect.addFlashAttribute("ok", "portal.colaboradores.ok.invitado");
        } else {
            redirect.addFlashAttribute("ok", edicion
                    ? "portal.colaboradores.ok.actualizado" : "portal.colaboradores.ok.creado");
        }
        return "redirect:/portal/colaboradores";
    }

    // ---------- Activar / desactivar e invitar ----------

    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        Optional<Colaborador> encontrado = colaboradorService.buscarPorId(id);
        if (encontrado.isEmpty()) {
            redirect.addFlashAttribute("error", "portal.colaboradores.error.noExiste");
            return "redirect:/portal/colaboradores";
        }
        Colaborador c = encontrado.get();
        boolean desactivar = "ACTIVO".equals(c.getEstado());
        if (desactivar) {
            if (c.getCorreo() != null && principal != null && c.getCorreo().equalsIgnoreCase(principal.getName())) {
                redirect.addFlashAttribute("error", "portal.colaboradores.error.propio");
                return "redirect:/portal/colaboradores";
            }
            if (esUltimoAdministrador(c)) {
                redirect.addFlashAttribute("error", "portal.colaboradores.error.ultimoAdmin");
                return "redirect:/portal/colaboradores";
            }
        }
        c.setEstado(desactivar ? "INACTIVO" : "ACTIVO");
        colaboradorService.guardar(c);
        redirect.addFlashAttribute("ok", desactivar
                ? "portal.colaboradores.ok.desactivado" : "portal.colaboradores.ok.activado");
        return "redirect:/portal/colaboradores";
    }

    @PostMapping("/{id}/invitar")
    public String invitar(@PathVariable Long id, RedirectAttributes redirect) {
        Optional<Colaborador> encontrado = colaboradorService.buscarPorId(id);
        if (encontrado.isEmpty() || encontrado.get().getCorreo() == null) {
            redirect.addFlashAttribute("error", "portal.colaboradores.error.sinCorreo");
            return "redirect:/portal/colaboradores";
        }
        recuperacionService.enviarInvitacion(encontrado.get());
        redirect.addFlashAttribute("ok", "portal.colaboradores.ok.invitado");
        return "redirect:/portal/colaboradores";
    }

    // ---------- Validaciones y apoyo ----------

    private List<String> validar(ColaboradorForm form, Rol rol, Colaborador existente) {
        List<String> errores = new ArrayList<>();
        if (form.getNombre().isEmpty() || form.getNombre().length() > 80) {
            errores.add("portal.colaboradores.error.nombre");
        }
        if (form.getArea() == null || !AREAS.contains(form.getArea())) {
            errores.add("portal.colaboradores.error.area");
        }
        if (form.getPuesto().isEmpty() || form.getPuesto().length() > 60) {
            errores.add("portal.colaboradores.error.puesto");
        }
        if (rol == null) {
            errores.add("portal.colaboradores.error.rol");
        }
        String correo = form.getCorreo();
        if (!correo.isEmpty()) {
            if (correo.length() > 100 || !CORREO.matcher(correo).matches()) {
                errores.add("portal.colaboradores.error.correo");
            } else {
                Optional<Colaborador> otro = colaboradorService.buscarPorCorreo(correo);
                if (otro.isPresent() && (existente == null || !otro.get().getId().equals(existente.getId()))) {
                    errores.add("portal.colaboradores.error.correoDuplicado");
                }
            }
        }
        // no se le puede quitar el rol de administrador a quien es el único que queda
        if (existente != null && rol != null && !Permisos.ADMIN.equals(rol.getCodigo()) && esUltimoAdministrador(existente)) {
            errores.add("portal.colaboradores.error.ultimoAdmin");
        }
        return errores;
    }

    // true si es administrador activo con acceso y no hay otro
    private boolean esUltimoAdministrador(Colaborador c) {
        boolean esAdmin = c.getRol() != null && Permisos.ADMIN.equals(c.getRol().getCodigo())
                && "ACTIVO".equals(c.getEstado()) && c.getPassword() != null;
        return esAdmin && colaboradorService.contarAdministradoresActivos() <= 1;
    }

    private void prepararForm(Model model, boolean edicion) {
        model.addAttribute("roles", rolService.getRoles());
        model.addAttribute("areas", AREAS);
        model.addAttribute("edicion", edicion);
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }

    // "María Rojas" -> "MR"; "Sendry" -> "S"
    private static String iniciales(String nombre) {
        StringBuilder sb = new StringBuilder();
        for (String palabra : nombre.split("\\s+")) {
            if (!palabra.isEmpty() && sb.length() < 2) {
                sb.append(Character.toUpperCase(palabra.charAt(0)));
            }
        }
        return sb.toString();
    }
}
